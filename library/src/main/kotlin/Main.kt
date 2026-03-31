import com.istarvin.cloudstream.pluginmanager.PluginManager
import com.istarvin.cloudstream.pluginmanager.PluginManagerConfig
import kotlin.io.path.Path

suspend fun main() {
    val pluginManager = PluginManager(PluginManagerConfig(Path("tmp")))

//    val repoUrl = "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json"

    println(pluginManager.listInstalledPlugins())
    println(pluginManager.loadAllPlugins())
//    println(pluginManager.refreshCatalogs())

}