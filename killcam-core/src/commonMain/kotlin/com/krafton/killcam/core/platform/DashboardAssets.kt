package com.krafton.killcam.core.platform

import com.krafton.killcam.core.util.isFile
import com.krafton.killcam.core.util.readBytes
import kotlinx.io.files.Path

/** Where the built dashboard (`killcam-web/`) and the replay page (`killcam-replay/`) are read from. */
public fun interface AssetSource {
    /** The bytes of [path] (such as `killcam-web/index.html`), or null when there is no such asset. */
    public fun read(path: String): ByteArray?
}

/** Assets in a directory: the iOS agent points it at the copy inside its framework. */
public class DirectoryAssets(private val root: Path) : AssetSource {
    override fun read(path: String): ByteArray? {
        if (path.split('/').any { it == ".." }) return null
        val file = Path(root, path)
        return if (file.isFile()) file.readBytes() else null
    }
}

public object DashboardAssets {
    /** Set by a host that keeps the assets somewhere the platform default does not look. */
    public var source: AssetSource? = null

    public fun read(path: String): ByteArray? = (source ?: platformAssets).read(path)
}

/** The assets a platform ships by default: the classpath on the JVM, nothing on iOS until a host sets one. */
internal expect val platformAssets: AssetSource
