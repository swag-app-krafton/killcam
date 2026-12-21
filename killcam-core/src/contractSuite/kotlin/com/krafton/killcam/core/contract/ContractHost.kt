package com.krafton.killcam.core.contract

/** One running agent on a loopback port, as the contract suite sees it. */
interface ContractHost {
    val port: Int
    val base: String get() = "http://127.0.0.1:$port"
    fun stop()
}
