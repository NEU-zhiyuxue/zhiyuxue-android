package com.zhiyuxue.app

import android.app.Application

class BlogApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Application.appContainer: AppContainer
    get() = (this as BlogApp).container
