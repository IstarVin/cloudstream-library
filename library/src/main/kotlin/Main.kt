import com.istarvin.cloudstream.pluginmanager.PluginManager
import com.istarvin.cloudstream.pluginmanager.PluginManagerConfig
import kotlin.io.path.Path

suspend fun main() {
    val pluginManager = PluginManager(PluginManagerConfig(Path("tmp")))

    println(pluginManager.listInstalledPlugins())
    println(pluginManager.loadAllPlugins())
    println(pluginManager.listProviders())

    val res = pluginManager.search("StreamPlay", "pursuit of jade")

    println(res)
}