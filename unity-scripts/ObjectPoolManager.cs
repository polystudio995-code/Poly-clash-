using System.Collections.Generic;
using UnityEngine;
using UnityEngine.U2D;

/// <summary>
/// Zero-GC Object Pool Manager for a 2D mobile game featuring a central deploying unit
/// that spawns Level-1 Miniature Tanks and Triangular Traps.
/// Tuned for budget Android devices (e.g., Realme 9i 5G):
/// - Zero Instantiate/Destroy during gameplay (pre-warmed on Awake).
/// - Centralized Update loop (no per-object MonoBehaviour.Update bridge overhead).
/// - Squared-distance checks instead of continuous Physics2D queries.
/// - Single SpriteAtlas + sharedMaterial assignment to keep draw calls under 15.
/// </summary>
[DisallowMultipleComponent]
public sealed class ObjectPoolManager : MonoBehaviour
{
    public static ObjectPoolManager Instance { get; private set; }

    [Header("Prefabs (No Heavy Physics2D Needed)")]
    [SerializeField] private GameObject miniTankPrefab;
    [SerializeField] private GameObject triangleTrapPrefab;

    [Header("Pool Sizes (Pre-Warmed in Awake)")]
    [Range(20, 30)]
    [SerializeField] private int miniTankMaxCount = 25;

    [Range(50, 100)]
    [SerializeField] private int triangleTrapMaxCount = 75;

    [SerializeField] private bool recycleOldestWhenFull = true;

    [Header("Single Sprite Atlas Batching (< 15 Draw Calls)")]
    [SerializeField] private SpriteAtlas sharedUnitAtlas;
    [SerializeField] private string miniTankSpriteName = "mini_tank_lv1";
    [SerializeField] private string triangleTrapSpriteName = "triangle_trap";
    [SerializeField] private Material sharedBatchedMaterial;

    [Header("Lightweight Collision Radii (Squared Distance)")]
    [SerializeField] private float miniTankRadius = 0.35f;
    [SerializeField] private float triangleTrapRadius = 0.30f;

    [Header("Optional Arena Bounds (0 = Disabled)")]
    [SerializeField] private float arenaHalfWidth = 14f;
    [SerializeField] private float arenaHalfHeight = 14f;

    [Header("Trap Drag (Lightweight Kinematic Deceleration)")]
    [SerializeField] private float trapDampingPerSecond = 3.2f;

    // Publicly inspectable pre-allocated queues matching the required naming.
    public Queue<GameObject> miniTankPool;
    public Queue<GameObject> triangleTrapPool;

    // Pre-allocated internal state containers for zero-GC centralized updates.
    private readonly Dictionary<int, MiniTankData> _tankLookup = new Dictionary<int, MiniTankData>(32);
    private readonly Dictionary<int, TriangleTrapData> _trapLookup = new Dictionary<int, TriangleTrapData>(128);
    private readonly List<MiniTankData> _activeTanks = new List<MiniTankData>(32);
    private readonly List<TriangleTrapData> _activeTraps = new List<TriangleTrapData>(128);

    private Transform _tankContainer;
    private Transform _trapContainer;
    private Sprite _cachedTankSprite;
    private Sprite _cachedTrapSprite;

    private float _tankRadiusSq;
    private float _trapRadiusSq;

    private sealed class MiniTankData
    {
        public GameObject gameObject;
        public Transform transform;
        public Rigidbody2D optionalBody;
        public Vector2 velocity;
        public float lifetime;
        public float age;
        public bool isActive;
        public int activeListIndex = -1;
    }

    private sealed class TriangleTrapData
    {
        public GameObject gameObject;
        public Transform transform;
        public Rigidbody2D optionalBody;
        public Vector2 velocity;
        public float lifetime;
        public float age;
        public bool isActive;
        public int activeListIndex = -1;
    }

    public int ActiveMiniTankCount => _activeTanks.Count;
    public int ActiveTriangleTrapCount => _activeTraps.Count;

    private void Awake()
    {
        if (Instance != null && Instance != this)
        {
            Destroy(gameObject);
            return;
        }
        Instance = this;

        miniTankPool = new Queue<GameObject>(miniTankMaxCount);
        triangleTrapPool = new Queue<GameObject>(triangleTrapMaxCount);

        _tankRadiusSq = miniTankRadius * miniTankRadius;
        _trapRadiusSq = triangleTrapRadius * triangleTrapRadius;

        _tankContainer = new GameObject("Pool_MiniTanks").transform;
        _tankContainer.SetParent(transform, false);

        _trapContainer = new GameObject("Pool_TriangleTraps").transform;
        _trapContainer.SetParent(transform, false);

        CacheAtlasSprites();
        PreWarmPools();
    }

    private void CacheAtlasSprites()
    {
        if (sharedUnitAtlas == null) return;

        if (!string.IsNullOrEmpty(miniTankSpriteName))
        {
            _cachedTankSprite = sharedUnitAtlas.GetSprite(miniTankSpriteName);
        }
        if (!string.IsNullOrEmpty(triangleTrapSpriteName))
        {
            _cachedTrapSprite = sharedUnitAtlas.GetSprite(triangleTrapSpriteName);
        }
    }

    /// <summary>
    /// Instantiates and configures every pooled object once during Awake.
    /// Zero Instantiate calls happen after this method returns.
    /// </summary>
    private void PreWarmPools()
    {
        if (miniTankPrefab != null)
        {
            for (int i = 0; i < miniTankMaxCount; i++)
            {
                GameObject obj = Instantiate(miniTankPrefab, _tankContainer);
                obj.SetActive(false);

                ApplyBatching(obj, _cachedTankSprite);
                Rigidbody2D rb = DisableHeavyPhysics(obj);

                MiniTankData data = new MiniTankData
                {
                    gameObject = obj,
                    transform = obj.transform,
                    optionalBody = rb,
                    velocity = Vector2.zero,
                    lifetime = 0f,
                    age = 0f,
                    isActive = false,
                    activeListIndex = -1
                };

                _tankLookup.Add(obj.GetInstanceID(), data);
                miniTankPool.Enqueue(obj);
            }
        }

        if (triangleTrapPrefab != null)
        {
            for (int i = 0; i < triangleTrapMaxCount; i++)
            {
                GameObject obj = Instantiate(triangleTrapPrefab, _trapContainer);
                obj.SetActive(false);

                ApplyBatching(obj, _cachedTrapSprite);
                Rigidbody2D rb = DisableHeavyPhysics(obj);

                TriangleTrapData data = new TriangleTrapData
                {
                    gameObject = obj,
                    transform = obj.transform,
                    optionalBody = rb,
                    velocity = Vector2.zero,
                    lifetime = 0f,
                    age = 0f,
                    isActive = false,
                    activeListIndex = -1
                };

                _trapLookup.Add(obj.GetInstanceID(), data);
                triangleTrapPool.Enqueue(obj);
            }
        }
    }

    private void ApplyBatching(GameObject obj, Sprite atlasSprite)
    {
        SpriteRenderer sr = obj.GetComponent<SpriteRenderer>();
        if (sr == null) return;

        if (atlasSprite != null)
        {
            sr.sprite = atlasSprite;
        }
        // Use sharedMaterial so Unity batches all units into the same draw call.
        if (sharedBatchedMaterial != null)
        {
            sr.sharedMaterial = sharedBatchedMaterial;
        }
    }

    private static Rigidbody2D DisableHeavyPhysics(GameObject obj)
    {
        Rigidbody2D rb = obj.GetComponent<Rigidbody2D>();
        if (rb != null)
        {
            rb.simulated = false;
            rb.bodyType = RigidbodyType2D.Kinematic;
            rb.gravityScale = 0f;
            SetBodyVelocityZero(rb);
        }
        return rb;
    }

    private static void SetBodyVelocityZero(Rigidbody2D rb)
    {
        if (rb == null) return;
#if UNITY_6000_0_OR_NEWER
        rb.linearVelocity = Vector2.zero;
#else
        rb.velocity = Vector2.zero;
#endif
        rb.angularVelocity = 0f;
    }

    // =========================================================================
    // MINI-TANK POOL API
    // =========================================================================

    /// <summary>
    /// Retrieves an inactive Level-1 Mini-Tank from the pool, activates it,
    /// positions it, and initializes its movement velocity.
    /// </summary>
    public GameObject SpawnMiniTank(Vector2 position, Vector2 direction, float speed, float lifetime = 12f)
    {
        if (miniTankPool.Count == 0)
        {
            if (recycleOldestWhenFull && _activeTanks.Count > 0)
            {
                DeactivateMiniTank(_activeTanks[0].gameObject);
            }
            else
            {
                return null;
            }
        }

        GameObject tank = miniTankPool.Dequeue();
        MiniTankData data = _tankLookup[tank.GetInstanceID()];

        float sqrMag = direction.sqrMagnitude;
        Vector2 dirNorm = sqrMag > 0.0001f ? direction / Mathf.Sqrt(sqrMag) : Vector2.right;

        Transform t = data.transform;
        t.SetPositionAndRotation(
            new Vector3(position.x, position.y, 0f),
            Quaternion.Euler(0f, 0f, Mathf.Atan2(dirNorm.y, dirNorm.x) * Mathf.Rad2Deg)
        );

        data.velocity = dirNorm * speed;
        data.lifetime = lifetime;
        data.age = 0f;
        data.isActive = true;
        data.activeListIndex = _activeTanks.Count;
        _activeTanks.Add(data);

        tank.SetActive(true);
        return tank;
    }

    /// <summary>
    /// Resets velocity, disables the Mini-Tank, and returns it to miniTankPool.
    /// Safe against double-deactivation.
    /// </summary>
    public void DeactivateMiniTank(GameObject tank)
    {
        if (tank == null) return;
        if (!_tankLookup.TryGetValue(tank.GetInstanceID(), out MiniTankData data)) return;
        if (!data.isActive) return;

        data.isActive = false;
        data.velocity = Vector2.zero;
        data.age = 0f;
        SetBodyVelocityZero(data.optionalBody);

        RemoveActiveTankAtSwap(data.activeListIndex);
        data.activeListIndex = -1;

        tank.SetActive(false);
        miniTankPool.Enqueue(tank);
    }

    // =========================================================================
    // TRIANGLE TRAP POOL API
    // =========================================================================

    /// <summary>
    /// Retrieves an inactive Triangular Trap from the pool and activates it.
    /// </summary>
    public GameObject SpawnTriangleTrap(Vector2 position, float rotationDeg = 0f, float lifetime = 10f)
    {
        return SpawnTriangleTrap(position, Vector2.zero, rotationDeg, lifetime);
    }

    /// <summary>
    /// Overload supporting an initial launch velocity that damps down smoothly without Physics2D.
    /// </summary>
    public GameObject SpawnTriangleTrap(Vector2 position, Vector2 launchVelocity, float rotationDeg, float lifetime)
    {
        if (triangleTrapPool.Count == 0)
        {
            if (recycleOldestWhenFull && _activeTraps.Count > 0)
            {
                DeactivateTriangleTrap(_activeTraps[0].gameObject);
            }
            else
            {
                return null;
            }
        }

        GameObject trap = triangleTrapPool.Dequeue();
        TriangleTrapData data = _trapLookup[trap.GetInstanceID()];

        Transform t = data.transform;
        t.SetPositionAndRotation(
            new Vector3(position.x, position.y, 0f),
            Quaternion.Euler(0f, 0f, rotationDeg)
        );

        data.velocity = launchVelocity;
        data.lifetime = lifetime;
        data.age = 0f;
        data.isActive = true;
        data.activeListIndex = _activeTraps.Count;
        _activeTraps.Add(data);

        trap.SetActive(true);
        return trap;
    }

    /// <summary>
    /// Resets velocity, disables the Triangular Trap, and returns it to triangleTrapPool.
    /// Safe against double-deactivation.
    /// </summary>
    public void DeactivateTriangleTrap(GameObject trap)
    {
        if (trap == null) return;
        if (!_trapLookup.TryGetValue(trap.GetInstanceID(), out TriangleTrapData data)) return;
        if (!data.isActive) return;

        data.isActive = false;
        data.velocity = Vector2.zero;
        data.age = 0f;
        SetBodyVelocityZero(data.optionalBody);

        RemoveActiveTrapAtSwap(data.activeListIndex);
        data.activeListIndex = -1;

        trap.SetActive(false);
        triangleTrapPool.Enqueue(trap);
    }

    // =========================================================================
    // CENTRALIZED ZERO-ALLOCATION UPDATE LOOP
    // =========================================================================

    private void Update()
    {
        float dt = Time.deltaTime;
        bool checkBounds = arenaHalfWidth > 0f && arenaHalfHeight > 0f;

        // Iterate backward so O(1) swap-removal never skips an element.
        for (int i = _activeTanks.Count - 1; i >= 0; i--)
        {
            MiniTankData tank = _activeTanks[i];
            tank.age += dt;
            if (tank.lifetime > 0f && tank.age >= tank.lifetime)
            {
                DeactivateMiniTank(tank.gameObject);
                continue;
            }

            Vector3 pos = tank.transform.position;
            pos.x += tank.velocity.x * dt;
            pos.y += tank.velocity.y * dt;

            if (checkBounds &&
                (pos.x > arenaHalfWidth || pos.x < -arenaHalfWidth ||
                 pos.y > arenaHalfHeight || pos.y < -arenaHalfHeight))
            {
                DeactivateMiniTank(tank.gameObject);
                continue;
            }

            tank.transform.position = pos;
        }

        float dampingFactor = Mathf.Exp(-trapDampingPerSecond * dt);
        for (int i = _activeTraps.Count - 1; i >= 0; i--)
        {
            TriangleTrapData trap = _activeTraps[i];
            trap.age += dt;
            if (trap.lifetime > 0f && trap.age >= trap.lifetime)
            {
                DeactivateTriangleTrap(trap.gameObject);
                continue;
            }

            if (trap.velocity.sqrMagnitude > 0.0004f)
            {
                Vector3 pos = trap.transform.position;
                pos.x += trap.velocity.x * dt;
                pos.y += trap.velocity.y * dt;
                trap.velocity *= dampingFactor;
                trap.transform.position = pos;
            }
        }
    }

    // =========================================================================
    // LIGHTWEIGHT DISTANCE COLLISION HELPERS (NO PHYSICS2D QUERIES)
    // =========================================================================

    /// <summary>
    /// Fast squared-distance hit check against active Mini-Tanks.
    /// Returns the hit GameObject or null without allocating.
    /// </summary>
    public GameObject CheckMiniTankHit(Vector2 targetPos, float targetRadius)
    {
        float combinedR = miniTankRadius + targetRadius;
        float combinedRSq = combinedR * combinedR;

        for (int i = _activeTanks.Count - 1; i >= 0; i--)
        {
            Vector3 p = _activeTanks[i].transform.position;
            float dx = p.x - targetPos.x;
            float dy = p.y - targetPos.y;
            if (dx * dx + dy * dy <= combinedRSq)
            {
                return _activeTanks[i].gameObject;
            }
        }
        return null;
    }

    /// <summary>
    /// Fast squared-distance hit check against active Triangular Traps.
    /// Returns the hit GameObject or null without allocating.
    /// </summary>
    public GameObject CheckTriangleTrapHit(Vector2 targetPos, float targetRadius)
    {
        float combinedR = triangleTrapRadius + targetRadius;
        float combinedRSq = combinedR * combinedR;

        for (int i = _activeTraps.Count - 1; i >= 0; i--)
        {
            Vector3 p = _activeTraps[i].transform.position;
            float dx = p.x - targetPos.x;
            float dy = p.y - targetPos.y;
            if (dx * dx + dy * dy <= combinedRSq)
            {
                return _activeTraps[i].gameObject;
            }
        }
        return null;
    }

    private void RemoveActiveTankAtSwap(int index)
    {
        int last = _activeTanks.Count - 1;
        if (index < 0 || index > last) return;

        if (index != last)
        {
            MiniTankData swapped = _activeTanks[last];
            _activeTanks[index] = swapped;
            swapped.activeListIndex = index;
        }
        _activeTanks.RemoveAt(last);
    }

    private void RemoveActiveTrapAtSwap(int index)
    {
        int last = _activeTraps.Count - 1;
        if (index < 0 || index > last) return;

        if (index != last)
        {
            TriangleTrapData swapped = _activeTraps[last];
            _activeTraps[index] = swapped;
            swapped.activeListIndex = index;
        }
        _activeTraps.RemoveAt(last);
    }

    private void OnDestroy()
    {
        if (Instance == this)
        {
            Instance = null;
        }
        _activeTanks.Clear();
        _activeTraps.Clear();
        _tankLookup.Clear();
        _trapLookup.Clear();
        miniTankPool?.Clear();
        triangleTrapPool?.Clear();
    }
}
