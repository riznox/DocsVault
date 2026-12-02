package io.docvault.app.ui.navigation

object Routes {
    // Onboarding
    const val WELCOME = "welcome"
    const val PRIVACY_EXPLANATION = "privacy_explanation"
    const val PERMISSION_CONSENT = "permission_consent"

    // Main Bottom Nav Tabs
    const val HOME = "home"
    const val LIBRARY = "library"
    const val LIBRARY_WITH_CATEGORY = "library?categoryId={categoryId}"
    const val SMART_SEARCH = "smart_search"
    const val SETTINGS = "settings"

    // Secondary Library / Organization
    const val CATEGORIES = "categories"
    const val FAVORITES = "favorites"

    // Document Ingestion & Viewing
    const val ADD_DOCUMENT = "add_document"
    const val CAMERA_SCANNER = "camera_scanner"
    const val DOCUMENT_PROCESSING = "document_processing"
    const val DOCUMENT_PREVIEW = "document_preview/{documentId}"
    const val DOCUMENT_DETAILS = "document_details/{documentId}"

    // Trust, Privacy, Backup & Permissions
    const val PRIVACY_POLICY = "privacy_policy"
    const val OPEN_SOURCE_LICENCES = "open_source_licences"
    const val BACKUP_RESTORE = "backup_restore"
    const val PERMISSIONS_MANAGEMENT = "permissions_management"

    fun libraryRoute(categoryId: String? = null): String {
        return if (categoryId != null) "library?categoryId=$categoryId" else LIBRARY
    }

    fun documentPreviewRoute(documentId: String) = "document_preview/$documentId"
    fun documentDetailsRoute(documentId: String) = "document_details/$documentId"
}
