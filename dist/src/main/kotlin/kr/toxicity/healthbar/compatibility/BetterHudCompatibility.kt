package kr.toxicity.healthbar.compatibility

import kr.toxicity.healthbar.manager.CompatibilityManager
import kr.toxicity.healthbar.manager.ConfigManagerImpl
import kr.toxicity.healthbar.util.PLUGIN
import kr.toxicity.hud.api.BetterHudAPI
import kr.toxicity.hud.api.manager.ShaderManager
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets

class BetterHudCompatibility : Compatibility {

    private fun List<String>.range(key: String): List<String> {
        val list = ArrayList<String>()
        var add = false
        forEach {
            if (it.trim() == key) {
                if (!add) add = true
                else return list
            } else if (add) {
                list.add(it)
            }
        }
        return list
    }
    private fun loadShaderLine(name: String) = PLUGIN.getResource(name)?.let {
        InputStreamReader(it, StandardCharsets.UTF_8).buffered().use { reader ->
            reader.readLines()
        }
    } ?: emptyList()

    override fun accept() {
        CompatibilityManager.hookOtherShaders = true
        BetterHudAPI.inst().shaderManager.run {
            addConstant("DISPLAY_HEIGHT", "8192.0 / 40.0")
            addTagSupplier(ShaderManager.ShaderType.TEXT_VERTEX) {
                if (ConfigManagerImpl.useCoreShaders()) {
                    // 26.3 text shader has no ChunkOffset; the legacy snippet breaks the whole pack on the client.
                    val vsh = loadShaderLine("betterhealthbar_26_3/text.vsh")
                    ShaderManager.newTag()
                        // The main snippet reads Sampler0, which BetterHud declares only outside GUI/see-through.
                        .add("GenerateOtherMainMethod",
                            listOf("#if !defined(IS_GUI) && !defined(IS_SEE_THROUGH)") + vsh.range("//GenerateOtherMainMethod") + "#endif")
                        // BetterHud's text.vsh already declares `out float applyColor`.
                        .add("GenerateOtherDefinedMethod",
                            vsh.range("//GenerateOtherDefinedMethod").filterNot { it.contains("applyColor;") })
                } else ShaderManager.newTag()
            }
            addTagSupplier(ShaderManager.ShaderType.TEXT_FRAGMENT) {
                if (ConfigManagerImpl.useCoreShaders()) {
                    val fsh = loadShaderLine("betterhealthbar_26_3/text.fsh")
                    ShaderManager.newTag()
                        .add("GenerateOtherMainMethod", fsh.range("//GenerateOtherMainMethod"))
                        .add("GenerateOtherDefinedMethod", fsh.range("//GenerateOtherDefinedMethod"))
                } else ShaderManager.newTag()
            }
        }
    }
}