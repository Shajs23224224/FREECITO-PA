package com.omega.ai.game
import com.omega.core.executive.HudLine
fun main(){
    val p=MatchPlan()
    var ts=4_000_000_000L
    fun read(vararg lines:HudLine)=p.observe(++ts,lines.toList(),null)
    fun line(s:String,x:Float=.5f,y:Float=.5f)=HudLine(s,x,y)
    fun accept(vararg lines:HudLine):String{
        check(read(*lines)==null)
        val a=checkNotNull(read(*lines))
        val token=p.begin(a)
        check(read(*lines)==null)
        p.finish(token,true,++ts)
        return a.label
    }
    check(p.canJoinGround(true,emptyList()))
    check(!p.canJoinGround(false,listOf("campo de tiro")))
    check(!p.canJoinGround(true,listOf("saltar")))
    check(!p.canJoinGround(true,listOf("iniciar")))
    check(read(line("Iniciar"))==null)
    accept(line("Battle Royale"),line("Iniciar"))
    accept(line("Saltar"),line("Mapa",.1f,.1f))
    val map=arrayOf(line("Peak"),line("Mill",.8f),line("Factory",.2f),line("Avión",.23f),line("Cerrar",.9f,.1f))
    check(accept(*map)=="factory")
    accept(*map)
    accept(line("Saltar"))
    check(p.stage==MatchPlan.Stage.DESCENT && p.destination=="factory")
    check(p.canJoinGround(true,listOf("hp 140/200")))
    check(!p.canJoinGround(true,listOf("hp 140/200","paracaidas")))
    println("PASS visible lobby, map, destination, close and single jump")
}
