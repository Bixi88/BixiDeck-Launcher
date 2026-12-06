package com.example.decklauncher

import android.app.Activity
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast

/**
 * Riceve la richiesta "aggiungi scorciatoia" di altre app (es. Moonlight > tieni premuto su un gioco >
 * crea scorciatoia). Funziona solo se BIXIDECK è il launcher predefinito. Non ha interfaccia: accetta e si chiude.
 */
class PinShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val la = getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
            val req = la.getPinItemRequest(intent)
            if (req != null && req.isValid && req.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT) {
                val label = req.shortcutInfo?.shortLabel?.toString().orEmpty()
                if (req.accept()) {
                    Toast.makeText(this, "AGGIUNTO A BIXIDECK: $label", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "IMPOSSIBILE AGGIUNGERE LA SCORCIATOIA", Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
