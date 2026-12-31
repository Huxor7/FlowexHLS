# FlowexHLS R8 混淆与瘦身规则
# 依赖库（AndroidX / Compose / Media3 / OkHttp / MaterialKolor）均自带 consumer rules，
# 这里只补充应用自身必须保留的入口与属性，不整体 keep material-icons-extended，
# 以便 R8 自动剔除 2000+ 未引用的图标类，显著缩减安装包体积。

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations
-keep class com.makise.flowexhls.BuildConfig { *; }

# 枚举名与常量名参与持久化（Progress.Stage / ThemeMode / DownloadMode / ExternalEntryMode / FontChoice），
# 必须与 valueOf() 保持一致，禁止混淆
-keep class com.makise.flowexhls.** extends java.lang.Enum { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# 保留测试与调试用的源文件行号，方便通过诊断日志定位问题
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# 序列化数据类由 org.json 手工编解码，不依赖反射；无需额外 keep
# 忽略非运行环境的缺失类告警
-dontwarn kotlinx.coroutines.**
-dontwarn androidx.compose.**
