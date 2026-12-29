package tool

import com.intellij.execution.ExecutionException
import com.intellij.execution.RunContentExecutor
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.filters.ExceptionFilters
import com.intellij.execution.filters.TextConsoleBuilderFactory
import com.intellij.execution.process.KillableColoredProcessHandler
import com.intellij.execution.process.ProcessEvent
import com.intellij.execution.process.ProcessListener
import com.intellij.execution.process.ProcessTerminatedListener
import com.intellij.execution.ui.RunContentDescriptor
import com.intellij.execution.ui.RunContentManager
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.search.GlobalSearchScope
import com.jetbrains.rd.ui.bedsl.dsl.icon
import java.awt.BorderLayout
import javax.swing.JPanel

internal object FlatmodTaskRunner {
    fun run(project: Project, file: VirtualFile?, task: FlatmodTask) {
        val path: String
        val name: String
        if (file == null) {
            path = project.guessProjectDir()!!.path
            name = "global"
        } else {
            if (!file.isValid) return
            path = file.parent.path
            name = file.name
        }

        val commandLine = GeneralCommandLine(task.command)
            .withWorkDirectory(path)
            .withCharset(Charsets.UTF_8)
            .withParentEnvironmentType(GeneralCommandLine.ParentEnvironmentType.CONSOLE)

        try {
            FileDocumentManager.getInstance().saveAllDocuments()
            val handler = KillableColoredProcessHandler(commandLine)
            ProcessTerminatedListener.attach(handler)

            fun isTerminated() = handler.isProcessTerminated || handler.isProcessTerminating

            val console = TextConsoleBuilderFactory.getInstance().createBuilder(project).console
            ExceptionFilters.getFilters(GlobalSearchScope.allScope(project))
                .forEach { console.addMessageFilter(it) }
            console.attachToProcess(handler)

            val actions = DefaultActionGroup(
                object : DumbAwareAction("Rerun", null, AllIcons.Actions.Restart) {
                    override fun actionPerformed(e: AnActionEvent) = run(project, file, task)

                    override fun update(e: AnActionEvent) {
                        e.presentation.isEnabled = !handler.isProcessTerminating
                    }

                    override fun getActionUpdateThread(): ActionUpdateThread {
                        return ActionUpdateThread.EDT
                    }
                },
                object : DumbAwareAction("Stop", null, AllIcons.Actions.Suspend) {
                    override fun actionPerformed(e: AnActionEvent) = handler.destroyProcess()

                    override fun update(e: AnActionEvent) {
                        e.presentation.isEnabled = !isTerminated()
                    }

                    override fun getActionUpdateThread(): ActionUpdateThread {
                        return ActionUpdateThread.EDT
                    }
                },
            )
            val toolbar = ActionManager.getInstance()
                .createActionToolbar("FlatmodConsole", actions, false)

            val panel = JPanel(BorderLayout())
            panel.add(console.component, BorderLayout.CENTER)
            panel.add(toolbar.component, BorderLayout.WEST)
            toolbar.targetComponent = panel

            val descriptor = RunContentDescriptor(console, handler, panel, "${task.name} [$name]")
            descriptor.isAutoFocusContent = true
            Disposer.register(descriptor, console)

            RunContentManager.getInstance(project)
                .showRunContent(DefaultRunExecutor.getRunExecutorInstance(), descriptor)
            handler.addProcessListener(object : ProcessListener {
                override fun processTerminated(event: ProcessEvent) {
                    VfsUtil.markDirtyAndRefresh(true, true, true, project.guessProjectDir())
                }
            })
            handler.startNotify()
        } catch (e: ExecutionException) {
            Messages.showErrorDialog(project, e.message, "Flatmod Task Failed")
        }
    }
}