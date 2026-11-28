package com.billform.cdmanager.navigation

/** 导航目的地。见 docs/03-规格契约.md UI-01 / UI-08。 */
object Destinations {
    const val BILLS = "bills"
    const val UPCOMING = "upcoming"
    const val MAINTAIN = "maintain"
    const val SETTINGS = "settings"

    const val CERTIFICATE_LIST = "certificate_list"
    const val ABOUT = "about"

    /** 设置页的提醒权限子页（UI-26）。 */
    const val SETTINGS_PERMISSIONS = "settings_permissions"

    /** 设置页的日历信息子页（UI-27）。 */
    const val SETTINGS_CALENDAR = "settings_calendar"

    /** 相关信息页的说明子页（UI-24）。 */
    const val ABOUT_PRIVACY = "about_privacy"
    const val ABOUT_REMINDER = "about_reminder"
    const val ABOUT_HELP = "about_help"
    const val ABOUT_CHANGELOG = "about_changelog"

    const val ARG_CERTIFICATE_ID = "certificateId"

    const val CERTIFICATE_FORM = "certificate_form"
    const val CERTIFICATE_FORM_ROUTE = "$CERTIFICATE_FORM?$ARG_CERTIFICATE_ID={$ARG_CERTIFICATE_ID}"

    fun certificateForm(certificateId: String? = null): String =
        "$CERTIFICATE_FORM?$ARG_CERTIFICATE_ID=${certificateId.orEmpty()}"
}
