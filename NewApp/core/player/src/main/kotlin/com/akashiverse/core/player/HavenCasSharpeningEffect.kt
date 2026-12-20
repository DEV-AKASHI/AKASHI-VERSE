package com.akashiverse.core.player

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/**
 * Filtro ligero OpenGL ES 2.0 de Nitidez Adaptativa por Contraste (CAS, estilo AMD FSR 1.0)
 * para Media3 / ExoPlayer.
 *
 * - Corre 100 % en GPU (0 copias a CPU, 0 librerías nativas extra).
 * - Realza bordes locales (anime, rostros, texto) acotando el peso en áreas planas para no
 *   amplificar ruido ni crear halos artificiales.
 */
@UnstableApi
internal class HavenCasSharpeningEffect(
    private val sharpness: Float,
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        CasShaderProgram(sharpness = sharpness.coerceIn(0f, 1f), useHdr = useHdr)

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean =
        sharpness <= 0.01f || inputHeight >= PlayerState.UHD_HEIGHT_PX

    private class CasShaderProgram(
        private val sharpness: Float,
        useHdr: Boolean,
    ) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity = */ 1) {

        private var glProgram: GlProgram? = null
        private var inputWidth: Int = 1
        private var inputHeight: Int = 1

        override fun configure(inputWidth: Int, inputHeight: Int): Size {
            this.inputWidth = inputWidth.coerceAtLeast(1)
            this.inputHeight = inputHeight.coerceAtLeast(1)
            if (glProgram == null) {
                try {
                    val program = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
                    program.setBufferAttribute(
                        "aFramePosition",
                        GlUtil.getNormalizedCoordinateBounds(),
                        GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
                    )
                    glProgram = program
                } catch (e: GlUtil.GlException) {
                    throw VideoFrameProcessingException(e)
                }
            }
            return Size(this.inputWidth, this.inputHeight)
        }

        override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
            val program = glProgram ?: return
            try {
                program.use()
                program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
                program.setFloatsUniform(
                    "uTexelSize",
                    floatArrayOf(1f / inputWidth.toFloat(), 1f / inputHeight.toFloat()),
                )
                program.setFloatUniform("uSharpness", sharpness)
                program.bindAttributesAndUniforms()
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                GlUtil.checkGlError()
            } catch (e: GlUtil.GlException) {
                throw VideoFrameProcessingException(e, presentationTimeUs)
            }
        }

        override fun release() {
            super.release()
            try {
                glProgram?.delete()
            } catch (e: GlUtil.GlException) {
                throw VideoFrameProcessingException(e)
            } finally {
                glProgram = null
            }
        }

        private companion object {
            const val VERTEX_SHADER = """
                #version 100
                attribute vec4 aFramePosition;
                varying vec2 vTexSamplingCoord;
                void main() {
                    gl_Position = aFramePosition;
                    vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
                }
            """

            const val FRAGMENT_SHADER = """
                #version 100
                precision mediump float;
                uniform sampler2D uTexSampler;
                uniform vec2 uTexelSize;
                uniform float uSharpness;
                varying vec2 vTexSamplingCoord;
                void main() {
                    vec3 c = texture2D(uTexSampler, vTexSamplingCoord).rgb;
                    vec3 n = texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0, -uTexelSize.y)).rgb;
                    vec3 s = texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0, uTexelSize.y)).rgb;
                    vec3 w = texture2D(uTexSampler, vTexSamplingCoord + vec2(-uTexelSize.x, 0.0)).rgb;
                    vec3 e = texture2D(uTexSampler, vTexSamplingCoord + vec2(uTexelSize.x, 0.0)).rgb;

                    vec3 mn = min(c, min(min(n, s), min(w, e)));
                    vec3 mx = max(c, max(max(n, s), max(w, e)));
                    vec3 amp = clamp(min(mn, 1.0 - mx) / max(mx, vec3(0.001)), 0.0, 1.0);
                    float wPeak = -0.18 * uSharpness;
                    vec3 weight = sqrt(amp) * wPeak;
                    vec3 sharpened = (c + (n + s + w + e) * weight) / (1.0 + 4.0 * weight);
                    vec3 contrasted = clamp((sharpened - 0.5) * (1.0 + 0.05 * uSharpness) + 0.5, 0.0, 1.0);
                    gl_FragColor = vec4(contrasted, 1.0);
                }
            """
        }
    }
}
