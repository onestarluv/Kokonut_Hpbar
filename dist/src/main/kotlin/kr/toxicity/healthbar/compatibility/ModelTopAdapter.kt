package kr.toxicity.healthbar.compatibility

import kr.toxicity.healthbar.api.modelengine.ModelAdapter
import kr.toxicity.model.api.bone.BonePosition
import kr.toxicity.model.api.bone.RenderedBone
import kr.toxicity.model.api.data.blueprint.BlueprintElement
import kr.toxicity.model.api.data.renderer.RenderPipeline
import kr.toxicity.model.api.data.renderer.RendererGroup
import kr.toxicity.model.api.tracker.EntityTrackerRegistry
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.joml.Matrix3f
import org.joml.Vector3f
import java.util.*
import kotlin.math.abs

/**
 * 모델이 있는 몹의 체력바 높이를 모델에서 눈에 보이는 가장 높은 곳에 맞춘다.
 *
 * Tracker.height() 는 h_/hi_ 로 시작하는 머리 뼈의 가운데 높이라서, 그런 뼈가 없는 모델(사슴 등)은 0 이 되고 뿔·모자도 무시한다.
 * 그래서 지금 자세의 큐브 꼭짓점으로 직접 구한다. 걸음마다 바가 출렁이지 않게 최근 [WINDOW] 동안의 최고값을 부드럽게 따라간다.
 * 플레이어(감정표현·연주 모델)는 예전 계산 그대로다.
 */
class ModelTopAdapter : ModelAdapter {

    private companion object {
        /** 체력바 기본 높이(default-height)는 눈높이에 더하는 값이라, 플레이어의 눈~정수리 간격만큼 뺀다. */
        const val EYE_TO_TOP = 0.2
        const val UPDATE = 50_000_000L
        const val WINDOW = 2_000_000_000L
        const val FOLLOW = 0.3

        val ZERO = Vector3f()
        val AXES = listOf(Vector3f(), Vector3f(1F, 0F, 0F), Vector3f(0F, 1F, 0F), Vector3f(0F, 0F, 1F))
            .map { BonePosition(ZERO, it, null) }
    }

    // Tracker 는 모델 이름, RendererGroup 은 뼈 UUID 로 같은지 비교해 다른 몹·변형 모델과 섞이므로, 개체마다 하나인 RenderPipeline 별로 둔다
    private val tops = Collections.synchronizedMap(WeakHashMap<RenderPipeline, Top>())

    override fun height(entity: Entity): Double? {
        val trackers = EntityTrackerRegistry.registry(entity.uniqueId)?.trackers() ?: return null
        if (entity is Player) return trackers.maxOfOrNull { it.height() }
        return trackers.mapNotNull { tracker ->
            top(tracker.pipeline)
        }.maxOrNull()?.minus(EYE_TO_TOP)
    }

    fun top(pipeline: RenderPipeline): Double? = tops.computeIfAbsent(pipeline) { Top() }.follow(pipeline)

    /** 모델 하나의 꼭대기 높이. 여러 플레이어의 체력바가 함께 읽는다. */
    private inner class Top {
        private val samples = ArrayDeque<Pair<Long, Double>>()
        private var updated = 0L
        private var shown: Double? = null
        private var shape: List<Pair<RenderedBone, List<Vector3f>>>? = null

        @Synchronized
        fun follow(pipeline: RenderPipeline): Double? {
            val now = System.nanoTime()
            val before = shown
            if (before != null && now - updated < UPDATE) return before
            val shape = shape ?: pipeline.stream().toList().map { it to corners(it.group) }.filter { it.second.isNotEmpty() }.also { shape = it }
            val top = shape.mapNotNull { (bone, points) -> top(bone, points) }.maxOrNull() ?: return before
            // 한동안 아무도 보지 않았으면 옛 높이에서 미끄러져 오지 않고 바로 맞춘다
            val resumed = before == null || now - updated > WINDOW
            updated = now
            if (resumed) samples.clear()
            samples.addLast(now to top)
            while (now - samples.first().first > WINDOW) samples.removeFirst()
            val target = samples.maxOf { it.second }
            return (if (resumed) target else before + (target - before) * FOLLOW).also { shown = it }
        }
    }

    /**
     * 뼈에 붙은 큐브의 지금 최고 높이(칸, 몹 크기 배율 포함). 숨긴 뼈는 null.
     *
     * RenderedBone.worldPosition() 은 뼈의 원점까지 그 뼈의 회전으로 돌려서, 회전한 뼈에서는 화면에 보이는 자리와 다르다.
     * 세 축의 방향(turn)은 맞으므로, 거기서 원래 원점을 되찾아 화면에 그리는 식(원점 + 회전한 꼭짓점)으로 다시 더한다.
     */
    private fun top(bone: RenderedBone, points: List<Vector3f>): Double? {
        val (o, x, y, z) = AXES.map { bone.worldPosition(it) }
        val turn = Matrix3f(x.sub(o), y.sub(o), z.sub(o))
        if (abs(turn.determinant()) < 1.0E-6F) return null    // 크기 0 으로 숨긴 부위
        val rotation = bone.rotation()
        fun toWorld(v: Vector3f) = v.mul(bone.hitBoxScale()).rotateX(-rotation.radianX()).rotateY(-rotation.radianY())
        val root = generateSequence(bone) { it.parent }.last().group.position
        val pivot = Matrix3f(turn).invert().transform(o.sub(toWorld(Vector3f(root)))).add(root)
        val base = toWorld(pivot).y
        return points.maxOf { base + turn.m01 * it.x + turn.m11 * it.y + turn.m21 * it.z }.toDouble()
    }

    /** 뼈 원점 기준 큐브 꼭짓점(칸). 좌표 규칙은 Kokonut_Model 의 BlueprintElement.Group.hitbox() 와 같다. */
    private fun corners(group: RendererGroup): List<Vector3f> {
        val bone = group.parent as? BlueprintElement.Group ?: return emptyList()
        if (!bone.visibility() || bone.name().rawName() == "hitbox") return emptyList()
        val pivot = bone.origin().invertXZ().toVector()
        return bone.children().filterIsInstance<BlueprintElement.Cube>().flatMap { cube ->
            val from = cube.from().toVector().sub(Vector3f(cube.inflate()))
            val to = cube.to().toVector().add(Vector3f(cube.inflate()))
            val origin = cube.origin().toVector()
            val rotation = cube.rotation().toQuaternionZYX()
            (0..<8).map {
                val point = Vector3f(
                    if (it and 1 == 0) from.x else to.x,
                    if (it and 2 == 0) from.y else to.y,
                    if (it and 4 == 0) from.z else to.z
                )
                point.sub(origin).rotate(rotation).add(origin).sub(pivot).div(16F)
                Vector3f(-point.x, point.y, -point.z)
            }
        }.distinct()
    }
}
