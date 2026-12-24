package dk.rohdef.mithfclient

import arrow.core.getOrElse
import com.fleeksoft.ksoup.Ksoup
import dk.rohdef.rfsimplejs.ast2.Program
import dk.rohdef.rfsimplejs.ast2.statement.Declaration
import dk.rohdef.rfsimplejs.ast2.statement.Identifier
import dk.rohdef.rfsimplejs.ast2.statement.literals.StringLiteral
import dk.rohdef.rfsimplejs.grammar.JavaScriptParser

class MithfParser {
    private val jsParser = JavaScriptParser()

    fun parseSsoCredentials(body: String): String {
        val scrpt = Ksoup.parse(body)
            .body()
            .select("script:not([src])")
            .first()

        val sbody = scrpt!!.data()

        val e = jsParser.parse(sbody) as Program
        val ce = e.findFirst {
            if (it is Declaration<*>) {
                it.declarations.containsKey(Identifier("TOK"))
            } else {
                false
            }
        }

        val tokVar = ce.getOrElse { TODO() } as Declaration<*>
        val tokStrLit = tokVar.declarations[Identifier("TOK")] as StringLiteral
        val tok = tokStrLit.value

        return tok
    }
}