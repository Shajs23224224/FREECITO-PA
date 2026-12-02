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
    check(p.canJoinGround(false,listOf("hp 150/200")))
    check(!p.canJoinGround(false,listOf("hp 150/200","paracaidas")))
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
    check(p.visibleLocality(listOf(line("peak",.12f,.13f)))=="peak")
    check(p.visibleLocality(listOf(line("peak",.12f,.13f),line("mill",.13f,.12f)))==null)
    val experienced=MatchPlan{if(it=="mill").35f else 0f}
    fun next(vararg lines:HudLine):String{
        check(experienced.observe(++ts,lines.toList(),null)==null)
        val a=checkNotNull(experienced.observe(++ts,lines.toList(),null))
        experienced.finish(experienced.begin(a),true,++ts)
        return a.label
    }
    next(line("Battle Royale"),line("Iniciar"))
    next(line("Saltar"),line("Mapa"))
    check(next(line("Peak"),line("Mill",.65f),line("Factory",.9f))=="mill")
    println("PASS visible lobby, map, destination, close and single jump")
}
