import kotlinx.coroutines.delay
import org.openrndr.PresentationMode
import org.openrndr.Program
import org.openrndr.application
import org.openrndr.color.ColorRGBa
import org.openrndr.draw.BlendMode
import org.openrndr.draw.ColorType
import org.openrndr.draw.colorBuffer
import org.openrndr.draw.isolatedWithTarget
import org.openrndr.draw.renderTarget
import org.openrndr.extra.color.colormatrix.tint
import org.openrndr.extra.fx.color.ColorCorrection
import org.openrndr.extra.gui.GUI
import org.openrndr.extra.parameters.ColorParameter
import org.openrndr.extra.parameters.DoubleParameter
import org.openrndr.extra.parameters.IntParameter
import org.openrndr.ffmpeg.PlayMode
import org.openrndr.ffmpeg.loadVideo
import org.openrndr.launch
import org.openrndr.panel.elements.P

fun main() {
    application {
        configure {
            width = 1920
            height = 1080
        }
        program {

            val gui = GUI()

            val video = loadVideo("data/videos/Untitled.mp4", mode = PlayMode.VIDEO)
            video.play()

            val cb = colorBuffer(width, height).apply {
                flipV = true
            }

            video.ended.listen {
                launch {
                    delay(100)
                    video.seek(0.0)
                    video.play()
                }
            }

            val rt = renderTarget(width, height) {
                colorBuffer(type = ColorType.FLOAT32)
                depthBuffer()
            }

            val cb2 = colorBuffer(width, height)

            val options = object {
                @DoubleParameter("opacity", 0.0, 1.0, precision = 3)
                var t = 0.01

                @ColorParameter("color matrix")
                var color = ColorRGBa.WHITE

                @IntParameter("fps", 0, 60)
                var fps = 60
            }

            gui.add(options)

            val cc = ColorCorrection()
            gui.add(cc)

            var lastFrameTime = 0.0

            extend(gui)
            extend {
                video.draw(false, true) {
                    it.copyTo(cb)
                }


                if (frameCount % options.fps.coerceAtLeast(1) == 0) {
                    drawer.isolatedWithTarget(rt) {
                        drawer.drawStyle.colorMatrix = tint(options.color.opacify(options.t))
                        drawer.image(cb)
                    }
                }

                rt.colorBuffer(0).copyTo(cb2)
                drawer.image(cb2)
            }
        }
    }
}