package com.iphopping

import android.content.Context

/**
 * Executed by the Shizuku server in a separate process that runs with the
 * ADB-shell UID (2000). That UID can run `svc`, `cmd connectivity` and write
 * secure settings — the exact things a normal app process is not allowed to do.
 *
 * Shizuku instantiates this class via one of the two constructors below, so
 * both must exist and neither may throw.
 */
class UserService() : IUserService.Stub() {

    @Suppress("unused")
    constructor(context: Context) : this()

    override fun destroy() {
        // Called by Shizuku when unbinding; end the hosting process.
        System.exit(0)
    }

    override fun exit() {
        destroy()
    }

    override fun exec(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val stdout = process.inputStream.bufferedReader().use { it.readText() }
            val stderr = process.errorStream.bufferedReader().use { it.readText() }
            val code = process.waitFor()
            buildString {
                append("exit=").append(code).append('\n')
                append(stdout)
                if (stderr.isNotEmpty()) append(stderr)
            }.trimEnd()
        } catch (t: Throwable) {
            "exit=-1\n${t.message ?: t.javaClass.simpleName}"
        }
    }
}
