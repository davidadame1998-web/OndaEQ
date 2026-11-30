package app.onda.eq

import android.app.Application
import com.google.android.material.color.DynamicColors

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // Material You: los colores siguen al sistema (Android 12+)
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}
