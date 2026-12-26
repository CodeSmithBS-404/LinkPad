# Targeted R8 rules for LinkPad.
# androidx.*, kotlin.*, kotlinx.*, Room, Coroutines, OkHttp, Coil 3, and
# kotlinx-serialization bundle their own consumer keep rules.

# Optional compile-only annotation references from Jsoup / JVM libraries
-dontwarn org.jspecify.**
-dontwarn javax.annotation.**
