package me.jxsnack.flatmod

import com.intellij.codeInspection.*
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.psi.*
import com.intellij.psi.search.FilenameIndex
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.CachedValueProvider.Result
import com.intellij.psi.util.CachedValuesManager
import com.intellij.psi.util.PsiModificationTracker

class CyclicImportInspection : AbstractBaseJavaLocalInspectionTool() {
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor {
        val project = holder.project
        val source = (holder.file as? PsiJavaFile)?.packageName
        if (source.isNullOrEmpty() || !hasFmod(project)) return PsiElementVisitor.EMPTY_VISITOR

        return object : JavaElementVisitor() {
            override fun visitImportStatement(statement: PsiImportStatement) = check(statement)
            override fun visitImportStaticStatement(statement: PsiImportStaticStatement) = check(statement)

            private fun check(statement: PsiImportStatementBase) {
                val target = targetPackage(statement) ?: return
                if (target == source) return
                val path = findPath(project, target, source) ?: return
                val cycle = (listOf(source) + path).joinToString(" -> ")
                holder.registerProblem(
                    statement,
                    "Cyclic package dependency: $cycle",
                    ProblemHighlightType.GENERIC_ERROR
                )
            }
        }
    }

    private fun hasFmod(project: Project): Boolean {
        return CachedValuesManager.getManager(project).getCachedValue(project) {
            val found = FilenameIndex
                .getAllFilesByExt(project, "fmod", GlobalSearchScope.projectScope(project))
                .isNotEmpty()
            Result.create(
                found,
                VirtualFileManager.VFS_STRUCTURE_MODIFICATIONS,
                ProjectRootManager.getInstance(project)
            )
        }
    }

    private fun targetPackage(statement: PsiImportStatementBase): String? {
        val element = if (statement is PsiImportStaticStatement) {
            statement.resolveTargetClass()
        } else {
            statement.resolve()
        }

        return when (element) {
            is PsiPackage -> element.qualifiedName
            is PsiClass -> (element.containingFile as? PsiClassOwner)?.packageName
            else -> null
        }
    }

    private fun dependencies(project: Project, name: String): Set<String> {
        val pkg = JavaPsiFacade.getInstance(project).findPackage(name) ?: return emptySet()
        return CachedValuesManager.getManager(project).getCachedValue(pkg) {
            val deps = pkg.getClasses(GlobalSearchScope.projectScope(project))
                .asSequence()
                .mapNotNull { it.containingFile as? PsiJavaFile }
                .distinct()
                .flatMap { it.importList?.allImportStatements?.toList().orEmpty() }
                .mapNotNull { targetPackage(it) }
                .filter { it != name }
                .toSet()
            Result.create(deps, PsiModificationTracker.MODIFICATION_COUNT)
        }
    }

    private fun findPath(project: Project, start: String, goal: String): List<String>? {
        val queue = ArrayDeque(listOf(listOf(start)))
        val seen = mutableSetOf(start)
        while (queue.isNotEmpty()) {
            val path = queue.removeFirst()
            for (next in dependencies(project, path.last())) {
                if (next == goal) return path + next
                if (seen.add(next)) queue.add(path + next)
            }
        }
        return null
    }
}