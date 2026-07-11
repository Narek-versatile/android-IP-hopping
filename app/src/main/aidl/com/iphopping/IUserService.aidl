// IUserService.aidl
package com.iphopping;

/**
 * Runs inside the Shizuku user-service process (ADB-shell UID).
 * The app calls exec() to run privileged shell commands it can't run itself.
 */
interface IUserService {
    // Reserved transaction code Shizuku uses to tear the service down.
    void destroy() = 16777114;

    void exit() = 1;

    // Runs `sh -c <command>` and returns "exit=<code>\n<combined output>".
    String exec(String command) = 2;
}
