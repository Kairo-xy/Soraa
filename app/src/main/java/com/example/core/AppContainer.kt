package com.example.core

import android.content.Context
import com.example.data.db.SoraDatabase
import com.example.data.prefs.SoraPreferences
import com.example.data.repository.SoraRepository

class AppContainer(context: Context) {
    val database: SoraDatabase = SoraDatabase.getInstance(context)
    val preferences: SoraPreferences = SoraPreferences(context)
    val importer: LocalMediaImporter = LocalMediaImporter(context)
    val catalogClient: MediaCatalogClient = MediaCatalogClient()
    val repository: SoraRepository = SoraRepository(database.soraDao(), importer)
}
