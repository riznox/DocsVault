package io.docvault.app

import android.app.Application
import io.docvault.app.data.backup.BackupManager
import io.docvault.app.data.db.DocVaultDatabase
import io.docvault.app.data.preferences.AppPreferences
import io.docvault.app.data.repository.DocumentRepository
import io.docvault.app.domain.ai.MlKitOcrEngine
import io.docvault.app.security.VaultCrypto

class AppContainer(application: Application) {
    val database: DocVaultDatabase = DocVaultDatabase.getInstance(application)
    val preferences: AppPreferences = AppPreferences(application)
    val ocrEngine: MlKitOcrEngine = MlKitOcrEngine(application)
    val repository: DocumentRepository = DocumentRepository(
        context = application,
        documentDao = database.documentDao(),
        categoryDao = database.categoryDao(),
        ocrEngine = ocrEngine
    )
    val backupManager: BackupManager = BackupManager(
        context = application,
        documentDao = database.documentDao(),
        categoryDao = database.categoryDao()
    )
}

class DocVaultApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        VaultCrypto.cleanSecureTempDir(this)
        container = AppContainer(this)
    }
}
