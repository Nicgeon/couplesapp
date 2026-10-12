package de.nicgeon.couplesapp

import android.app.Application
import android.content.Context
import de.nicgeon.couplesapp.core.i18n.AppLocale

class CouplesApplication : Application() {
    override fun attachBaseContext(base: Context) {
        AppLocale.init(base)
        super.attachBaseContext(AppLocale.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        AppLocale.init(this)
    }
}
