package de.hendrik.brainrotblock

import android.app.admin.DeviceAdminReceiver
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "Deinstallationsschutz: Bitte in BrainrotBlock eine Abschalt-Anfrage stellen und die Wartezeit abwarten."
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        DnsVpnService.healIfNeeded(context)
    }
}
