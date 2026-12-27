# R8 rules for release builds (R8 full mode, code + resource shrinking).
# The app uses no reflection, so nothing of its own needs keeping.

# Keep line numbers so Play Console crash reports can be de-obfuscated with the
# uploaded mapping.txt.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
