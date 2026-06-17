import kotlinx.coroutines.delay
import org.openrndr.application
import org.openrndr.color.ColorRGBa
import org.openrndr.draw.ColorType
import org.openrndr.draw.arrayTexture
import org.openrndr.draw.isolatedWithTarget
import org.openrndr.draw.renderTarget
import org.openrndr.draw.shadeStyle
import org.openrndr.extra.fx.Post
import org.openrndr.extra.fx.color.ColorCorrection
import org.openrndr.extra.gui.WindowedGUI
import org.openrndr.extra.parameters.ColorParameter
import org.openrndr.extra.parameters.DoubleParameter
import org.openrndr.extra.parameters.IntParameter
import org.openrndr.ffmpeg.PlayMode
import org.openrndr.ffmpeg.loadVideo
import org.openrndr.launch

fun main() {
    application {
        configure {
            width = 720
            height = 576
        }
        program {

            val gui = WindowedGUI()

            val video = loadVideo("data/videos/Duplex.mp4", mode = PlayMode.VIDEO)
            video.play()
            video.ended.listen {
                launch {
                    delay(100)
                    video.seek(0.0)
                    video.play()
                }
            }

            // --- frame history ------------------------------------------------
            // WARNING: you had 1023 layers of FLOAT32 RGBA. At 720x576 that's
            // ~6.3 GB of VRAM, plus 1023 texture fetches per pixel per frame.
            // Start small and only push it up if your GPU can take it.
            val layerCount = 120
            val history = arrayTexture(width, height, layerCount, type = ColorType.FLOAT32)

            // captures the current video frame so we can copy it into the ring buffer
            val frameRT = renderTarget(width, height) {
                colorBuffer(type = ColorType.FLOAT32)
            }

            // where the accumulation pass renders to
            val accumRT = renderTarget(width, height) {
                colorBuffer(type = ColorType.FLOAT32)
            }

            // ring-buffer bookkeeping: instead of physically shifting every layer
            // down each frame, remember where "now" is and let the shader read
            // the layers back in chronological order.
            var writeIndex = 0
            var filled = 0

            val options = object {
                @DoubleParameter("opacity", 0.0, 1.0, precision = 3)
                var t = 0.01

                @ColorParameter("color matrix")
                var color = ColorRGBa.WHITE

                // frames between history pushes. 1 = every frame (smooth trail),
                // higher = time-lapse-ish. (this was your "fps" knob, renamed.)
                @IntParameter("stride", 1, 60)
                var stride = 1
            }
            gui.add(options)

            val cc = ColorCorrection()
            gui.add(cc)

            extend(gui)
            extend(Post()) {
                post { input, output ->
                    cc.apply(input, output)
                }
            }
            extend {
                // keep the video decoding every frame; render it into frameRT
                drawer.isolatedWithTarget(frameRT) {
                    drawer.clear(ColorRGBa.TRANSPARENT)
                    video.draw(drawer)
                }

                // push the newest frame into the ring buffer every `stride` frames
                if (frameCount % options.stride.coerceAtLeast(1) == 0) {
                    frameRT.colorBuffer(0).copyTo(history, writeIndex)
                    writeIndex = (writeIndex + 1) % layerCount
                    if (filled < layerCount) filled++
                }

                // accumulation pass: blend every stored frame, oldest -> newest
                drawer.isolatedWithTarget(accumRT) {
                    drawer.clear(ColorRGBa.TRANSPARENT)
                    drawer.stroke = null
                    drawer.fill = ColorRGBa.WHITE
                    drawer.shadeStyle = shadeStyle {
                        fragmentPreamble = """
                            const int LAYER_COUNT = $layerCount;
                            const vec3 W = vec3(0.2125, 0.7154, 0.0721);
                        """.trimIndent()
                        fragmentTransform = """
                            vec2 uv = c_boundsPosition.xy;
                            // if the result comes out upside down, uncomment:
                            // uv.y = 1.0 - uv.y;

                            int n = max(p_filled, 1);
                            // oldest valid layer currently in the ring
                            int start = (p_writeIndex - n + LAYER_COUNT * 2) % LAYER_COUNT;

                            vec4 acc = texture(p_history, vec3(uv, float(start % LAYER_COUNT)));
                            for (int i = 1; i < LAYER_COUNT; i++) {
                                if (i >= n) break;
                                int layer = (start + i) % LAYER_COUNT;
                                vec4 ci = texture(p_history, vec3(uv, float(layer)));
                                acc = mix(acc, ci, p_t);   // newer frame folded on top
                            }

                            float a = acc.a * dot(acc.rgb, W);
                            x_fill = vec4(acc.rgb, a);
                        """.trimIndent()
                        parameter("history", history)
                        parameter("t", options.t)
                        parameter("writeIndex", writeIndex)
                        parameter("filled", filled)
                    }
                    drawer.rectangle(drawer.bounds)
                }

                drawer.image(accumRT.colorBuffer(0))
            }
        }
    }
}