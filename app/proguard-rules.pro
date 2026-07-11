# Keep the Shizuku user service and its AIDL stub — instantiated reflectively
# by the Shizuku server in a separate process.
-keep class com.iphopping.UserService { *; }
-keep class com.iphopping.IUserService { *; }
-keep class com.iphopping.IUserService$Stub { *; }
-keep class * extends android.os.Binder { *; }
