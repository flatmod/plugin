package me.jxsnack.flatmod.lang

import com.intellij.icons.AllIcons
import com.intellij.lang.Language
import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.util.NlsContexts
import com.intellij.openapi.util.NlsSafe
import org.jetbrains.annotations.NonNls
import javax.swing.Icon

object FlatmodLanguage : Language("Flatmod")

object FlatmodFileType : LanguageFileType(FlatmodLanguage) {
    override fun getName(): @NonNls String {
        return "Flatmod"
    }

    override fun getDescription(): @NlsContexts.Label String {
        return "Flatmod project file"
    }

    override fun getDefaultExtension(): @NlsSafe String {
        return "fmod"
    }

    override fun getIcon(): Icon {
        return AllIcons.FileTypes.Config
    }
}