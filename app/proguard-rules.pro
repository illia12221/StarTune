# Dependencies provide their own consumer rules for R8.
# Manifest components (KokosApp, MainActivity, MusicService) are kept automatically by AAPT2.

# Keep no-arg constructor for Google Cast OptionsProvider instantiated via reflection
# (play-services-cast-framework consumer rules already keep its public methods).
-keep class * implements com.google.android.gms.cast.framework.OptionsProvider {
    public <init>();
}
