import com.istarvin.cloudstream.pluginmanager.PluginManager
import com.istarvin.cloudstream.pluginmanager.PluginManagerConfig
import com.istarvin.cloudstream.pluginmanager.getMainPage
import kotlin.io.path.Path

suspend fun main() {
    val pluginManager = PluginManager(PluginManagerConfig(Path("tmp")))

//    val repoUrl = "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json"

    pluginManager.listInstalledPlugins()

    val asd = pluginManager.getProvider("StreamPlay")
    if (asd != null) {
        asd.mainPage.first().let {
            val res = asd.getMainPage(1, it)

            println(res)
        }
        asd.mainPage
    }
}