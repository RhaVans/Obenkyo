package com.Obenkyo

import android.app.Application
import com.Obenkyo.data.repository.ObenkyoRepository

class ObenkyoApp : Application() {

    val repository: ObenkyoRepository by lazy {
        ObenkyoRepository(applicationContext)
    }
}
