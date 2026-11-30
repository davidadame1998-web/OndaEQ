package app.onda.eq

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect

/** Los reproductores avisan aquí cuando abren o cierran una sesión de audio. */
class SessionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        EqEngine.init(context)
        val id = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
        when (intent.action) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> {
                EqEngine.openSession(id)
                if (EqEngine.state.enabled) EqService.start(context)
            }
            AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> EqEngine.closeSession(id)
        }
    }
}
