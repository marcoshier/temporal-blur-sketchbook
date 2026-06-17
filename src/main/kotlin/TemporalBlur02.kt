import kotlinx.coroutines.delay
import org.openrndr.MouseTracker
import org.openrndr.application
import org.openrndr.draw.colorBuffer
import org.openrndr.extra.fx.Post
import org.openrndr.extra.fx.blur.FrameBlur
import org.openrndr.extra.gui.GUI
import org.openrndr.extra.gui.addTo
import org.openrndr.extra.temporalblur.TemporalBlur
import org.openrndr.ffmpeg.PlayMode
import org.openrndr.ffmpeg.loadVideo
import org.openrndr.launch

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

            video.ended.listen {
                launch {
                    delay(100)
                    video.seek(0.0)
                    video.play()
                }
            }

            extend(Post()) {
                val fb = FrameBlur().addTo(gui)
                post { input, output ->
                    fb.apply(input, output)
                }
            }
            extend(gui)
            extend {
                video.draw(drawer)
//
//                tb.enabled = mt.pressedButtons.isNotEmpty()
//
//                drawer.defaults()
//                drawer.image(cb)

            }
        }
    }
}