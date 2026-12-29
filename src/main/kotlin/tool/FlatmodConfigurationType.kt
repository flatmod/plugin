package tool

import com.intellij.execution.*
import com.intellij.execution.configurations.*
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.process.*
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.icons.AllIcons
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.openapi.util.NotNullLazyValue
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBTextField
import com.intellij.util.execution.ParametersListUtil
import com.intellij.util.ui.FormBuilder
import java.io.File
import javax.swing.JComponent

class FlatmodConfigurationType : SimpleConfigurationType(
    "FlatmodTask", "Flatmod Gradle", "Runs a Flatmod Gradle task",
    NotNullLazyValue.createValue { AllIcons.Actions.RunAnything },
), DumbAware {
    override fun createTemplateConfiguration(project: Project): RunConfiguration =
        FlatmodRunConfiguration(project, this)

    override fun getOptionsClass() = FlatmodRunOptions::class.java
}

class FlatmodRunOptions : RunConfigurationOptions() {
    var filePath by string()
    var arguments by string()
}

class FlatmodRunConfiguration(project: Project, factory: ConfigurationFactory) :
    RunConfigurationBase<FlatmodRunOptions>(project, factory, null) {

    public override fun getOptions() = super.getOptions() as FlatmodRunOptions

    override fun getConfigurationEditor(): SettingsEditor<out RunConfiguration> =
        FlatmodSettingsEditor(project)

    override fun checkConfiguration() {
        if (options.filePath.isNullOrBlank()) throw RuntimeConfigurationError("Select a Flatmod configuration file")
        if (options.arguments.isNullOrBlank()) throw RuntimeConfigurationError("Enter Gradle task and arguments")
    }

    override fun getState(executor: Executor, environment: ExecutionEnvironment): RunProfileState =
        object : CommandLineState(environment) {
            override fun startProcess(): ProcessHandler {
                val path = options.filePath ?: throw ExecutionException("No Flatmod configuration set")
                val args = ParametersListUtil.parse(options.arguments.orEmpty())

                val commandLine = GeneralCommandLine("fmod", "gradle", "-p", path)
                    .withParameters(args)
                    .withWorkDirectory(File(path).parent)
                    .withCharset(Charsets.UTF_8)
                    .withParentEnvironmentType(GeneralCommandLine.ParentEnvironmentType.CONSOLE)

                val handler = KillableColoredProcessHandler(commandLine)
                ProcessTerminatedListener.attach(handler)
                handler.addProcessListener(object : ProcessListener {
                    override fun processTerminated(event: ProcessEvent) {
                        val dir = project.guessProjectDir() ?: return
                        VfsUtil.markDirtyAndRefresh(true, true, true, dir)
                    }
                })
                return handler
            }
        }

    companion object {
        // for when we run it from the tool window
        fun launch(project: Project, file: VirtualFile, task: FlatmodTask) {
            val runManager = RunManager.getInstance(project)
            val type = ConfigurationTypeUtil.findConfigurationType(FlatmodConfigurationType::class.java)
            val args = ParametersListUtil.join(task.command.drop(4))

            val settings = runManager.getConfigurationSettingsList(type).find {
                val options = (it.configuration as FlatmodRunConfiguration).options
                options.filePath == file.path && options.arguments == args
            } ?: runManager.createConfiguration("$args [${file.name}]", type).also {
                val options = (it.configuration as FlatmodRunConfiguration).options
                options.filePath = file.path
                options.arguments = args
                runManager.setTemporaryConfiguration(it)
            }

            runManager.selectedConfiguration = settings
            ProgramRunnerUtil.executeConfiguration(settings, DefaultRunExecutor.getRunExecutorInstance())
        }
    }
}

private class FlatmodSettingsEditor(project: Project) : SettingsEditor<FlatmodRunConfiguration>() {
    private val arguments = JBTextField()
    private val file = TextFieldWithBrowseButton().apply {
        addBrowseFolderListener(project, FileChooserDescriptorFactory.createSingleFileDescriptor("fmod"))
    }

    override fun createEditor(): JComponent = FormBuilder.createFormBuilder()
        .addLabeledComponent("Run:", arguments)
        .addTooltip("For example: runClient --username Dev")
        .addLabeledComponent("Flatmod configuration file:", file)
        .panel

    override fun resetEditorFrom(s: FlatmodRunConfiguration) {
        arguments.text = s.options.arguments.orEmpty()
        file.text = s.options.filePath.orEmpty()
    }

    override fun applyEditorTo(s: FlatmodRunConfiguration) {
        s.options.arguments = arguments.text.trim()
        s.options.filePath = file.text.trim()
    }
}