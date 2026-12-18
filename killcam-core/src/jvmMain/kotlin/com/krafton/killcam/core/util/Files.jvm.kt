package com.krafton.killcam.core.util

import kotlinx.io.files.Path
import java.io.File

internal actual fun Path.lastModifiedMs(): Long = File(toString()).lastModified()
