package com.krafton.killcam.core.util

import kotlinx.io.files.Path
import java.io.File

/** The core's path type for a `java.io.File`, for the Android module and the JVM demo that hold files. */
public fun File.asKillcamPath(): Path = Path(path)
