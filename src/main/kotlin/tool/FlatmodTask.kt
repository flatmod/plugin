package tool

import com.intellij.icons.AllIcons
import javax.swing.Icon

data class FlatmodTask(val name: String, val command: List<String>, val icon: Icon = AllIcons.Actions.InlayGear, val isJavaTask: Boolean = false) {
    companion object {
        val clean = FlatmodTask("clean", listOf("fmod", "clean"), AllIcons.Actions.ClearCash)

        fun makeDocsTask(file: String): FlatmodTask = FlatmodTask("docs", listOf("fmod", "docs", "-p", file))
        fun makeBuildTask(file: String): FlatmodTask = FlatmodTask("build", listOf("fmod", "build", "-p", file))
        fun makeCheckTask(file: String): FlatmodTask = FlatmodTask("check", listOf("fmod", "check", "-p", file))
        fun makeGenTask(file: String): FlatmodTask = FlatmodTask("gen", listOf("fmod", "gen", "-p", file))

        fun makeRunClientTask(file: String): FlatmodTask =
            FlatmodTask("gradle runClient", listOf("fmod", "gradle", "-p", file, "runClient"), AllIcons.Actions.RunAnything, true)
        fun makeRunServerTask(file: String): FlatmodTask =
            FlatmodTask("gradle runServer", listOf("fmod", "gradle", "-p", file, "runServer"), AllIcons.Actions.RunAnything, true)

        fun allTasks(file: String): List<FlatmodTask> {
            return listOf(makeBuildTask(file), makeCheckTask(file), makeDocsTask(file), makeGenTask(file), makeRunClientTask(file), makeRunServerTask(file))
        }

        fun makeIdeaTask(file: String): FlatmodTask =
            FlatmodTask("idea", listOf("fmod", "idea", "-p", file), AllIcons.Empty)
    }
}