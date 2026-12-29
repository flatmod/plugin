package tool

import com.intellij.openapi.components.service
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.content.ContentFactory

class FlatmodToolWindowFactory : ToolWindowFactory, DumbAware {

    // Shown once a .fmod file is found
    override fun shouldBeAvailable(project: Project) = false

    override fun init(toolWindow: ToolWindow) {
        toolWindow.project.service<FlatmodTasksPanel>().watch(toolWindow)
    }

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val panel = project.service<FlatmodTasksPanel>()
        val content = ContentFactory.getInstance().createContent(panel.component, "", false)
        toolWindow.contentManager.addContent(content)
    }
}