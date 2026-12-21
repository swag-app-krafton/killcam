package com.krafton.killcam.core.contract

/** The core's own server, with a fake platform that has no optional sources: the JVM and iOS builds both run it. */
class CoreApiContractTest : ApiContractSuite() {
    override fun startHost(platform: String): ContractHost = ContractTarget(platform)
}
