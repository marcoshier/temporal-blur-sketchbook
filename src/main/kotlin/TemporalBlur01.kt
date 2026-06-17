import kotlinx.coroutines.delay
import org.openrndr.MouseTracker
import org.openrndr.application
import org.openrndr.draw.colorBuffer
import org.openrndr.extra.fx.Post
import org.openrndr.extra.fx.color.ColorCorrection
import org.openrndr.extra.gui.GUI
import org.openrndr.extra.gui.addTo
import org.openrndr.extra.temporalblur.TemporalBlur
import org.openrndr.ffmpeg.PlayMode
import org.openrndr.ffmpeg.ScreenRecorder
import org.openrndr.ffmpeg.loadVideo
import org.openrndr.launch

fun main() {
    application {
        configure {
            width = 1920
            height = 1080
        }
        program {

            extend(ScreenRecorder()) {
                frameClock = true
                frameRate = 60
            }


            val video = loadVideo("data/videos/Untitled.mp4", mode = PlayMode.VIDEO)
            video.play()

            video.ended.listen {
                launch {
                    delay(100)
                    application.exit()
                }
            }

            extend(TemporalBlur()) {
                this.fps = 60.0
                samples = 120
                duration = 1.0
            }

            extend {
                video.draw(drawer)

            }
        }
    }
}