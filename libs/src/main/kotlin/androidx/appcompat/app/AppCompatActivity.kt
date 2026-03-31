package androidx.appcompat.app

/**
 * Stub AppCompatActivity
 */
abstract class AppCompatActivity {
    var supportFragmentManager: androidx.fragment.app.FragmentManager? = null
    var isFinishing: Boolean = false
    var isDestroyed: Boolean = false
}