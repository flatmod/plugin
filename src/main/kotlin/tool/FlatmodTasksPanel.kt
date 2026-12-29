package tool

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CustomShortcutSet
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.roots.ModuleRootEvent
import com.intellij.openapi.roots.ModuleRootListener
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileContentChangeEvent
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import com.intellij.openapi.wm.ToolWindow
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.DoubleClickListener
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.concurrency.AppExecutorUtil
import com.intellij.util.ui.tree.TreeUtil
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent
import javax.swing.JComponent
import javax.swing.JTree
import javax.swing.KeyStroke
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel

@Service(Service.Level.PROJECT)
class FlatmodTasksPanel(private val project: Project) {
    private data class TaskEntry(val file: VirtualFile?, val task: FlatmodTask)

    private val root = DefaultMutableTreeNode()
    private val model = DefaultTreeModel(root)
    private val tree = Tree(model)
    private var shownPaths = emptyList<String>()

    val component: JComponent
        field = SimpleToolWindowPanel(true, true)

    private val selectedTask: TaskEntry? get() =
        (tree.selectionPath?.lastPathComponent as? DefaultMutableTreeNode)?.userObject as? TaskEntry
    private val selectedConfig: VirtualFile? get() {
        val node = tree.selectionPath?.lastPathComponent as? DefaultMutableTreeNode
        return if ((node?.userObject as? TaskEntry) != null) {
            (node.userObject as TaskEntry).file
        } else {
            node?.userObject as? VirtualFile
        }
    }
    private var activeConfig: VirtualFile? = null;

    init {
        buildUi()
    }

    fun watch(toolWindow: ToolWindow) {
        val connection = project.messageBus.connect(toolWindow.disposable)

        connection.subscribe(VirtualFileManager.VFS_CHANGES, object : BulkFileListener {
            override fun after(events: List<VFileEvent>) {
                if (events.any { it !is VFileContentChangeEvent }) {
                    refresh(toolWindow)
                }
            }
        })

        connection.subscribe(ModuleRootListener.TOPIC, object : ModuleRootListener {
            override fun rootsChanged(event: ModuleRootEvent) = refresh(toolWindow)
        })

        refresh(toolWindow)
    }

    private fun refresh(toolWindow: ToolWindow) {
        ReadAction.nonBlocking<List<VirtualFile>> {
            FilenameIndex.getAllFilesByExt(project, "fmod", GlobalSearchScope.projectScope(project))
                .sortedBy { it.path }
        }.inSmartMode(project).expireWith(toolWindow.disposable).coalesceBy(this)
            .finishOnUiThread(ModalityState.defaultModalityState()) { files ->
                toolWindow.isAvailable = files.isNotEmpty()
                updateTree(files)
            }.submit(AppExecutorUtil.getAppExecutorService())
    }

    private fun updateTree(files: List<VirtualFile>) {
        val paths = files.map { it.path }
        if (paths == shownPaths) return
        shownPaths = paths

        root.removeAllChildren()
        root.add(DefaultMutableTreeNode(TaskEntry(null, FlatmodTask.clean)))
        for (file in files) {
            val group = DefaultMutableTreeNode(file)
            FlatmodTask.allTasks(file.path).forEach {
                group.add(DefaultMutableTreeNode(TaskEntry(file, it)))
            }
            root.add(group)
        }

        model.reload()
        TreeUtil.expandAll(tree)
    }

    private fun buildUi() {
        tree.isRootVisible = false
        tree.showsRootHandles = true
        tree.cellRenderer = object : ColoredTreeCellRenderer() {
            override fun customizeCellRenderer(
                tree: JTree, value: Any?, selected: Boolean, expanded: Boolean,
                leaf: Boolean, row: Int, hasFocus: Boolean,
            ) {
                when (val item = (value as? DefaultMutableTreeNode)?.userObject) {
                    is VirtualFile -> renderFile(this, item)
                    is TaskEntry -> {
                        icon = item.task.icon
                        append(item.task.name)
                    }
                }
            }
        }

        val reloadAction = object : DumbAwareAction(
            "Reload Active Configuration", "Reload active configuration", AllIcons.Actions.Refresh,
        ) {
            override fun actionPerformed(e: AnActionEvent) {
                if (activeConfig == null) return
                runTask(TaskEntry(activeConfig, FlatmodTask.makeIdeaTask(activeConfig!!.path)))
            }

            override fun update(e: AnActionEvent) {
                e.presentation.isEnabled = activeConfig != null
            }

            override fun getActionUpdateThread() = ActionUpdateThread.EDT
        }

        val selectAction = object : DumbAwareAction(
            "Use as Active Configuration", "Change the selected configuration", AllIcons.Actions.SetDefault
        ) {
            override fun actionPerformed(e: AnActionEvent) {
                activeConfig = selectedConfig
            }

            override fun update(e: AnActionEvent) {
                if (activeConfig == null) {
                    e.presentation.isEnabled = selectedConfig != null
                } else {
                    e.presentation.isEnabled = selectedConfig != null && selectedConfig != activeConfig
                }
            }

            override fun getActionUpdateThread() = ActionUpdateThread.EDT
        }

        val toolbar =
            ActionManager.getInstance().createActionToolbar("FlatmodToolWindow", DefaultActionGroup(reloadAction, selectAction), true)
        toolbar.targetComponent = tree

        object : DoubleClickListener() {
            override fun onDoubleClick(event: MouseEvent): Boolean {
                if (selectedTask == null) return false
                runTask(selectedTask!!)
                return true
            }
        }.installOn(tree)

        component.toolbar = toolbar.component
        component.setContent(ScrollPaneFactory.createScrollPane(tree))
    }

    private fun renderFile(renderer: ColoredTreeCellRenderer, file: VirtualFile) {
        renderer.icon = AllIcons.FileTypes.Config
        renderer.append(file.name)

        val baseDir = project.guessProjectDir() ?: return
        val parent = file.parent ?: return
        val relativePath = VfsUtilCore.getRelativePath(parent, baseDir)
        if (!relativePath.isNullOrEmpty()) {
            renderer.append("  $relativePath", SimpleTextAttributes.GRAYED_ATTRIBUTES)
        }
    }

    private fun runTask(entry: TaskEntry) {
        ApplicationManager.getApplication().invokeLater {
            val file = entry.file
            if (file != null && entry.task.isJavaTask) {
                FlatmodRunConfiguration.launch(project, file, entry.task)
            } else {
                FlatmodTaskRunner.run(project, file, entry.task)
            }
        }
    }
}