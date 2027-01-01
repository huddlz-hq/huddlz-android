package com.huddlz.app

import android.app.Application
import com.huddlz.app.data.EncryptedSessionStore
import com.huddlz.app.data.Huddlz
import com.huddlz.app.data.HuddlzApi
import okhttp3.HttpUrl.Companion.toHttpUrl

class HuddlzApp : Application() {
    val huddlz by lazy { Huddlz(HuddlzApi(BuildConfig.API_BASE_URL.toHttpUrl()), EncryptedSessionStore(this)) }
}
