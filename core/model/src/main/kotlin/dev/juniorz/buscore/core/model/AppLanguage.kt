package dev.juniorz.buscore.core.model

/** UI language chosen in "Cuenta". SYSTEM follows the phone (Spanish when it is neither es nor en). */
enum class AppLanguage(
    val tag: String?,
) {
    SYSTEM(null),
    ES("es"),
    EN("en"),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag != null && it.tag == tag?.substringBefore('-') } ?: SYSTEM
    }
}
