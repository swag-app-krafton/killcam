package com.facebook.react.views.view

import android.content.Context
import android.widget.FrameLayout

/** Stands in for React Native's view class: the reader tells it by its name, and the test has no React Native. */
class ReactViewGroup(context: Context) : FrameLayout(context)
