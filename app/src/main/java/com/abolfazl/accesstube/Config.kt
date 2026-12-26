package com.abolfazl.accesstube

object Config {
    // Telegram channel link. Change it here only.
    const val CHANNEL_URL = "https://t.me/abolfazl_abaspoor2007"

    // GitHub repository that publishes the releases (must be public).
    // https://github.com/AbolfazlAbaspoor/AccessTube
    // If either value is empty, the update checker stays switched off.
    const val GITHUB_OWNER = "AbolfazlAbaspoor"
    const val GITHUB_REPO = "AccessTube"

    // The release file of this app is named AccessTube-<version>.apk
    const val UPDATE_ASSET_PREFIX = "AccessTube-"
}
