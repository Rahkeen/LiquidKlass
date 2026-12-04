package dev.supergooey.liquidklass.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.intellij.lang.annotations.Language

/**
 * Upper bound on shapes merged into one surface (one [GlassGroup]). The
 * shader's uniform arrays are fixed-size; members beyond this draw on their
 * own.
 */
const val MAX_GLASS_SHAPES = 4

// Pre-refraction blur of the backdrop.
internal val GlassBlurRadius = 2.dp

// Chromatic aberration offset, in px at full refraction.
private const val GlassAberration = 32f

/**
 * Renders every registered glass shape in one pass: the shapes are merged into
 * a single smooth-union SDF (so neighbors blob together within `mergeRadius`),
 * extruded into a beveled height field, and the background is refracted through
 * that surface's normals with chromatic aberration, tinted per shape, and
 * finished with directional rim lighting.
 */
@Language("AGSL")
internal val GlassShaderSource = """
    uniform shader background;

    // Per-shape geometry (indices 0..count-1 are valid).
    uniform int count;
    uniform float2 centers[$MAX_GLASS_SHAPES];
    uniform float2 halfSizes[$MAX_GLASS_SHAPES];
    uniform float cornerRadii[$MAX_GLASS_SHAPES];
    // rgb = tint color, a = tint strength (0 = clear glass).
    uniform float4 tints[$MAX_GLASS_SHAPES];

    // Shared appearance.
    uniform float extrusion;
    uniform float bevelWidth;
    uniform float strength;
    uniform float aberration;
    uniform float lightAngle;
    uniform float fresnelPower;
    uniform float rimSharpness;
    uniform float rimStrength;
    uniform float rimFloor;
    uniform float mergeRadius;

    const int MAX_GLASS = $MAX_GLASS_SHAPES;
    const float eps = 2.0;

    struct Shape {
        float2 center;
        float2 halfSize;
        float radius;
    };

    // positive inside, 0 at edge, negative outside.
    float sdRoundedRect(float2 p, float2 halfSize, float cornerRadius) {
        cornerRadius = min(cornerRadius, min(halfSize.x, halfSize.y));
        float2 q = abs(p) - halfSize + cornerRadius;
        return -(length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - cornerRadius);
    }

    float smoothUnion(float a, float b, float k) {
        if (k <= 0.0) {
            return max(a, b);
        }
        float h = clamp(0.5 + 0.5 * (a - b) / k, 0.0, 1.0);
        return mix(b, a, h) + k * h * (1.0 - h);
    }

    // Merged distance field across every active shape.
    float sceneSDF(float2 point, Shape shapes[MAX_GLASS]) {
        float d = -1.0e5;
        for (int i = 0; i < MAX_GLASS; i++) {
            if (i < count) {
                Shape s = shapes[i];
                float di = sdRoundedRect(point - s.center, s.halfSize, s.radius);
                d = smoothUnion(d, di, mergeRadius);
            }
        }
        return d;
    }

    // Blends each shape's tint using the same per-pair weight smoothUnion
    // uses to blend distances, so the tint seam tracks the geometric seam:
    // pure per-shape tint away from other shapes, smoothly mixed where they
    // merge.
    float4 sceneTint(float2 point, Shape shapes[MAX_GLASS], float4 tints[MAX_GLASS]) {
        float d = -1.0e5;
        float4 tint = float4(0.0);
        for (int i = 0; i < MAX_GLASS; i++) {
            if (i < count) {
                Shape s = shapes[i];
                float di = sdRoundedRect(point - s.center, s.halfSize, s.radius);
                float h = mergeRadius <= 0.0
                    ? (d > di ? 1.0 : 0.0)
                    : clamp(0.5 + 0.5 * (d - di) / mergeRadius, 0.0, 1.0);
                tint = mix(tints[i], tint, h);
                d = smoothUnion(d, di, mergeRadius);
            }
        }
        return tint;
    }

    float sceneHeight(float2 point, Shape shapes[MAX_GLASS]) {
        float d = sceneSDF(point, shapes);
        float t = clamp(d / bevelWidth, 0.0, 1.0);
        return extrusion * sqrt(1.0 - (1.0 - t) * (1.0 - t));
    }

    float3 sceneNormal(float2 point, Shape shapes[MAX_GLASS]) {
        float hL = sceneHeight(point - float2(eps, 0.0), shapes);
        float hR = sceneHeight(point + float2(eps, 0.0), shapes);
        float hD = sceneHeight(point - float2(0.0, eps), shapes);
        float hU = sceneHeight(point + float2(0.0, eps), shapes);
        return normalize(float3(hL - hR, hD - hU, 2.0 * eps));
    }

    half4 main(float2 point) {
        Shape shapes[MAX_GLASS];
        for (int i = 0; i < MAX_GLASS; i++) {
            shapes[i] = Shape(centers[i], halfSizes[i], cornerRadii[i]);
        }

        float d = sceneSDF(point, shapes);
        float aa = 1.0;
        float mask = smoothstep(-aa, aa, d);
        if (mask <= 0.0) {
            return half4(0.0);
        }

        float3 n = sceneNormal(point, shapes);

        float3 viewDir = float3(0.0, 0.0, 1.0);
        float eta = 1.0 / 1.5;
        float3 refracted = refract(viewDir, n, eta);

        float2 offset = refracted.xy * strength;
        float2 abOffset = refracted.xy * aberration;
        half r = background.eval(point + offset + abOffset).r;
        half g = background.eval(point + offset).g;
        half b = background.eval(point + offset - abOffset).b;
        half3 refracted_color = half3(r, g, b);

        float4 tint = sceneTint(point, shapes, tints);
        half3 tinted_color = mix(refracted_color, half3(tint.rgb), tint.a);

        // Angled, mirrored rim lighting.
        float fresnel = pow(1.0 - dot(n, viewDir), fresnelPower);
        float2 lightDir = float2(cos(lightAngle), sin(lightAngle));
        float2 rimDir = normalize(n.xy + float2(1e-5, 0.0)); // adding epsilon nudge to avoid NaN
        float axis = dot(rimDir, lightDir);
        float directional = pow(abs(axis), rimSharpness);
        float rim = fresnel * (rimFloor + (1.0 - rimFloor) * directional) * rimStrength;
        half3 lit = clamp(tinted_color + half3(rim), 0.0, 1.0);

        return mix(half4(0.0), half4(lit, 1.0), mask);
    }
""".trimIndent()

// Sets the appearance uniforms shared by every glass shape (bevel, refraction,
// rim lighting, merge fillet). Everything outside `appearance` is fixed for
// now, except mergeRadius which callers can animate (e.g. to blob shapes
// together as they approach each other).
internal fun RuntimeShader.setGlassAppearanceUniforms(
    density: Density,
    appearance: GlassAppearance,
    mergeRadius: Dp,
) = with(density) {
    setFloatUniform("extrusion", appearance.extrusion.toPx())
    setFloatUniform("bevelWidth", appearance.bevelWidth.toPx())
    setFloatUniform("strength", appearance.strength)
    setFloatUniform("aberration", GlassAberration)
    setFloatUniform("lightAngle", Math.toRadians(45.0).toFloat())
    setFloatUniform("fresnelPower", 1f)
    setFloatUniform("rimSharpness", 4f)
    setFloatUniform("rimStrength", 1f)
    setFloatUniform("rimFloor", 0.15f)
    setFloatUniform("mergeRadius", mergeRadius.toPx())
}

// Flattens up to MAX_GLASS_SHAPES shapes into the shader's fixed-size
// geometry uniforms. `origin` re-bases each shape's scope-space center into
// the local space of the surface the shader is evaluated over.
internal fun RuntimeShader.setGlassGeometryUniforms(shapes: List<GlassBounds>, origin: Offset) {
    val active = shapes.take(MAX_GLASS_SHAPES)
    val centers = FloatArray(MAX_GLASS_SHAPES * 2)
    val halfSizes = FloatArray(MAX_GLASS_SHAPES * 2)
    val radii = FloatArray(MAX_GLASS_SHAPES)
    val tints = FloatArray(MAX_GLASS_SHAPES * 4)
    active.forEachIndexed { i, b ->
        centers[i * 2] = b.center.x - origin.x
        centers[i * 2 + 1] = b.center.y - origin.y
        halfSizes[i * 2] = b.halfSize.width
        halfSizes[i * 2 + 1] = b.halfSize.height
        radii[i] = b.cornerRadius
        tints[i * 4] = b.tint.red
        tints[i * 4 + 1] = b.tint.green
        tints[i * 4 + 2] = b.tint.blue
        tints[i * 4 + 3] = b.tint.alpha
    }
    setIntUniform("count", active.size)
    setFloatUniform("centers", centers)
    setFloatUniform("halfSizes", halfSizes)
    setFloatUniform("cornerRadii", radii)
    setFloatUniform("tints", tints)
}

// How far past its shapes a glass surface can draw (the merge fillet) or
// sample (refraction, aberration, blur), in px. A surface's backdrop must
// cover its shapes grown by this much to never sample past its own edge.
internal fun glassSampleReach(
    density: Density,
    appearance: GlassAppearance,
    mergeRadius: Dp,
    blurRadiusPx: Float,
): Float = with(density) { mergeRadius.toPx() } + appearance.strength + GlassAberration + blurRadiusPx

// Blurs the backdrop, then refracts it through the glass shader. A platform
// RenderEffect (not Compose's) so a native backdrop can take it as-is.
internal fun glassRenderEffect(shader: RuntimeShader, blurRadiusPx: Float): RenderEffect =
    RenderEffect.createChainEffect(
        RenderEffect.createRuntimeShaderEffect(shader, "background"),
        RenderEffect.createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
    )
