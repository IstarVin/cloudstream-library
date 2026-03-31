import com.istarvin.cloudstream.pluginmanager.PluginManager
import com.istarvin.cloudstream.pluginmanager.PluginManagerConfig
import com.istarvin.cloudstream.pluginmanager.getMainPage
import com.lagradost.cloudstream3.TvSeriesLoadResponse
import kotlin.io.path.Path

suspend fun main() {
    val pluginManager = PluginManager(PluginManagerConfig(Path("tmp")))

    pluginManager.loadAllPlugins()

    val streamPlay = pluginManager.getProvider("StreamPlay")

    streamPlay?.let {
        streamPlay.mainPage
        streamPlay.getMainPage(1, streamPlay.mainPage.first())

        val searchRes = streamPlay.search("pursuit of jade", 1) ?: return@let

        val loadRes = streamPlay.load(searchRes.items.first().url) ?: return@let

        if (loadRes is TvSeriesLoadResponse) {
            loadRes.episodes.first().let {
                streamPlay.loadLinks(
                    it.data,
                    false,
                    { sub ->
                        println(sub)
                    },
                    { link ->
                        println(link)
                    })
            }
        }
    }

}