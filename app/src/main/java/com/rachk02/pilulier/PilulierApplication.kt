package com.rachk02.pilulier

import android.app.Application
import com.rachk02.pilulier.donnees.BaseDePilulier
import com.rachk02.pilulier.donnees.Depot

class PilulierApplication : Application() {
    val depot: Depot by lazy { Depot(BaseDePilulier.ouvrir(this)) }
}
