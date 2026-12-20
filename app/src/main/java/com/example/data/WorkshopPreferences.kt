package com.example.data

import android.content.Context
import android.content.SharedPreferences

class WorkshopPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("fms_taller_prefs", Context.MODE_PRIVATE)

    var workshopWhatsapp: String
        get() = prefs.getString("workshop_whatsapp", "524420000000") ?: "524420000000"
        set(value) = prefs.edit().putString("workshop_whatsapp", value).apply()

    var workshopName: String
        get() = prefs.getString("workshop_name", "FMS Automotive Solutions") ?: "FMS Automotive Solutions"
        set(value) = prefs.edit().putString("workshop_name", value).apply()

    var workshopSignature: String
        get() = prefs.getString("workshop_signature", "Centro Técnico Especializado") ?: "Centro Técnico Especializado"
        set(value) = prefs.edit().putString("workshop_signature", value).apply()
}
