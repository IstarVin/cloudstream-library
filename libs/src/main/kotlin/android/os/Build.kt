package android.os

/**
 * Stub Build class that provides information about the Android build.
 * This is a compatibility layer for non-Android environments.
 */
object Build {
    /**
     * The brand (e.g., "generic")
     */
    const val BRAND = "generic"
    
    /**
     * The device name
     */
    const val DEVICE = "generic"
    
    /**
     * The manufacturer
     */
    const val MANUFACTURER = "unknown"
    
    /**
     * The model name
     */
    const val MODEL = "SDK"
    
    /**
     * The product name
     */
    const val PRODUCT = "sdk"
    
    /**
     * Various version values.
     */
    object VERSION {
        /**
         * The user-visible SDK version of the framework.
         * Set to API 26 (Android 8.0 Oreo) as a reasonable default
         * to support most modern features.
         */
        const val SDK_INT = 26
        
        /**
         * The Android version codename
         */
        const val CODENAME = "REL"
        
        /**
         * The user-visible version string (e.g., "8.0.0")
         */
        const val RELEASE = "8.0.0"
    }
    
    /**
     * Enumeration of the currently known SDK version codes.
     */
    object VERSION_CODES {
        const val BASE = 1
        const val BASE_1_1 = 2
        const val CUPCAKE = 3
        const val DONUT = 4
        const val ECLAIR = 5
        const val ECLAIR_0_1 = 6
        const val ECLAIR_MR1 = 7
        const val FROYO = 8
        const val GINGERBREAD = 9
        const val GINGERBREAD_MR1 = 10
        const val HONEYCOMB = 11
        const val HONEYCOMB_MR1 = 12
        const val HONEYCOMB_MR2 = 13
        const val ICE_CREAM_SANDWICH = 14
        const val ICE_CREAM_SANDWICH_MR1 = 15
        const val JELLY_BEAN = 16
        const val JELLY_BEAN_MR1 = 17
        const val JELLY_BEAN_MR2 = 18
        const val KITKAT = 19
        const val KITKAT_WATCH = 20
        const val LOLLIPOP = 21
        const val LOLLIPOP_MR1 = 22
        const val M = 23
        const val N = 24
        const val N_MR1 = 25
        const val O = 26
        const val O_MR1 = 27
        const val P = 28
        const val Q = 29
        const val R = 30
        const val S = 31
        const val S_V2 = 32
        const val TIRAMISU = 33
    }
}
