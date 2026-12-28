package me.jxsnack.flatmod.lang

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.extapi.psi.PsiFileBase
import com.intellij.lang.ASTNode
import com.intellij.lang.ParserDefinition
import com.intellij.lang.PsiParser
import com.intellij.lexer.EmptyLexer
import com.intellij.lexer.Lexer
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.psi.FileViewProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.tree.TokenSet

class FlatmodFile(viewProvider: FileViewProvider) : PsiFileBase(viewProvider, FlatmodLanguage) {
    override fun getFileType(): FileType = FlatmodFileType
}

class FlatmodParserDefinition : ParserDefinition {
    override fun createLexer(p0: Project?): Lexer = EmptyLexer()

    override fun createParser(project: Project?) = PsiParser { root, builder ->
        val marker = builder.mark()
        while (!builder.eof()) builder.advanceLexer()
        marker.done(root)
        builder.treeBuilt
    }

    override fun getFileNodeType(): IFileElementType = IFileElementType(FlatmodLanguage)
    override fun getCommentTokens(): TokenSet = TokenSet.EMPTY
    override fun getStringLiteralElements(): TokenSet = TokenSet.EMPTY

    override fun createElement(p0: ASTNode): PsiElement = ASTWrapperPsiElement(p0)

    override fun createFile(p0: FileViewProvider): PsiFile = FlatmodFile(p0)
}