package dk.rohdef.rfsimplejs.grammar.literal

import com.github.mpe85.grampa.grammar.AbstractGrammar
import dk.rohdef.rfsimplejs.ast2.statement.Statement
import dk.rohdef.rfsimplejs.ast2.statement.literals.StringLiteral

open class StringGrammar : AbstractGrammar<Statement>() {
    override fun start() = stringLiteral()

    open fun stringLiteral() = choice(
        doubleQuoteString(),
        singleQuoteString(),
    )

    open fun doubleQuoteString() = quotedString('"')

    open fun singleQuoteString() = quotedString('\'')

    open fun quotedString(quote: Char) = sequence(
        char(quote),
        zeroOrMore(
            choice(
                sequence(char('\\'), anyChar()),
                noneOfChars("$quote\\"),
            ),
        ),
        push {
            StringLiteral(it.previousMatch!!.toString())
        },
        char(quote),
    )
}