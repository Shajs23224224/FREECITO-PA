package com.omega.ai.game

import com.omega.core.executive.HudLine
import com.omega.core.executive.TrainingObservation
import kotlin.math.abs
import kotlin.math.hypot

/** One match per activation. Coordinates always come from the current game screen. */
internal class MatchPlan(private val landingBias:(String)->Float={0f}) {
    enum class Stage { LOBBY, FLIGHT, MAP, CLOSE, JUMP, DESCENT, DONE }
    data class Action(val stage:Stage,val label:String,val x:Float,val y:Float,val endX:Float=x,val endY:Float=y)
    var stage=Stage.LOBBY
        private set
    var destination:String?=null
        private set
    private var last=-1L
    private var previous:Action?=null
    private var pending:Action?=null
    private var generation=0L
    private var lastGesture=-1L
    private var groundFrames=0
    private var earliestFrame=-1L
    private val places=setOf("peak","clock tower","factory","pochinok","bimasakti strip","katulistiwa","observatory","sentosa","mill","riverside","plantation","hangar","shipyard","keraton","cape town","mars electric","rim nam village","bullseye","circuit","central","brasilia","fields","crossroads","moathouse","ski lodge","quarry","refinery","command post","bayfront","confinement","foundation","shrines")
    fun visibleLocality(lines:List<HudLine>):String? {
        val named=lines.filter{it.text in places}
        if(named.map{it.text}.distinct().size>=3)return null
        return named.filter{it.x<.3f&&it.y<.3f}.map{it.text}.distinct().singleOrNull()
    }
    val status get()=when(stage){
        Stage.LOBBY->"Buscando Battle Royale e Iniciar"
        Stage.FLIGHT->"Esperando el vuelo y el minimapa"
        Stage.MAP->"Leyendo localidades del mapa"
        Stage.CLOSE->"Destino: $destination · buscando cierre del mapa"
        Stage.JUMP->"Esperando el botón de salto hacia $destination"
        Stage.DESCENT->"Descenso hacia $destination"
        Stage.DONE->"Secuencia de salto terminada"
    }
    private val hpPattern=Regex("""hp\s*\d{1,4}\s*/\s*[1-9]\d{0,3}""")
    fun canJoinGround(stableHud:Boolean,words:List<String>):Boolean {
        val hitPoints=words.any{hpPattern.matches(it)}
        if((!stableHud && !hitPoints) || pending!=null)return false
        val airborne=words.any{it in setOf("saltar","jump","eject","pular","paracaidas","parachute","open parachute","abrir paracaidas","abrir paraquedas")}
        if(airborne || words.count{it in places}>=3)return false
        return when(stage){
            Stage.LOBBY -> !words.any{it in setOf("iniciar","start","comenzar","decolar")}
            Stage.FLIGHT -> stableHud && hitPoints && words.any{it in setOf("recoger","equipar","pick up","equip")}
            Stage.DONE -> true
            Stage.DESCENT -> words.any{it.startsWith("hp ")||it in setOf("recoger","equipar","pick up","equip")}
            else -> false
        }
    }
    fun invalidate(){generation++;pending=null;previous=null;groundFrames=0}
    fun observe(ts:Long,raw:List<HudLine>,joystick:FloatArray?):Action? {
        if(ts<=last || ts<=earliestFrame || pending!=null)return null
        if(ts-last>2_500_000_000L)previous=null
        last=ts
        val lines=raw.map{it.copy(text=TrainingObservation.normalize(it.text))}.filter{it.x in .01f.. .99f && it.y in .01f.. .99f}
        fun one(vararg words:String)=lines.singleOrNull{it.text in words}
        fun tap(l:HudLine?)=l?.let{Action(stage,it.text,it.x,it.y)}
        val named=lines.filter{it.text in places}.groupBy{it.text}.values.mapNotNull{it.singleOrNull()}
        val jump=one("saltar","sauter","jump","eject","pular")
        val close=one("cerrar","close","fechar")?:lines.singleOrNull{it.text in setOf("x","×","✕") && it.x>.65f && it.y<.35f}
        val fullMap=named.size>=3
        val aircraft=one("avion","plane","aviao")
        val mapButton=one("mapa","map","abrir mapa","open map")?:named.singleOrNull{it.x<.30f&&it.y<.30f}
        val candidate=when(stage){
            Stage.LOBBY->if(lines.any{it.text in setOf("battle royale","br clasico","br classic","br clasificatoria","br ranked","br ranqueado")}) tap(one("iniciar","start","comenzar","decolar")) else null
            Stage.FLIGHT->when {
                fullMap->{stage=Stage.MAP;previous=null;null}
                jump!=null -> tap(mapButton)
                else->null
            }
            Stage.MAP->if(fullMap){
                val originX=aircraft?.x?:.5f
                val originY=aircraft?.y?:.5f
                tap(named.minWithOrNull(compareBy<HudLine>{hypot((it.x-originX).toDouble(),(it.y-originY).toDouble())-landingBias(it.text).coerceIn(-.35f,.35f)}.thenBy{it.text}))
            } else null
            Stage.CLOSE->if(fullMap)tap(close) else if(jump!=null){stage=Stage.JUMP;previous=null;null} else null
            Stage.JUMP->if(!fullMap)tap(jump) else null
            Stage.DESCENT->{
                val aerial=one("abrir paracaidas","open parachute","paracaidas","parachute","abrir paraquedas")
                val grounded=joystick!=null && TrainingObservation.health(raw)!=null && aerial==null && jump==null && lines.any{it.text in setOf("recoger","pick up","equipar","equip")}
                groundFrames=if(grounded)groundFrames+1 else 0
                if(groundFrames>=2){stage=Stage.DONE;null}
                else {
                    val target=named.singleOrNull{it.text==destination && it.x in .15f.. .85f}
                    if(aerial!=null && !fullMap && target!=null && joystick!=null && ts-lastGesture>1_000_000_000L){
                        val dx=((target.x-.5f)*2).coerceIn(-1f,1f)
                        Action(stage,target.text,joystick[0],joystick[1],(joystick[0]+dx*joystick[2]).coerceIn(0f,1f),(joystick[1]-joystick[3]).coerceIn(0f,1f))
                    } else null
                }
            }
            Stage.DONE->null
        }
        val before=previous
        previous=candidate
        return candidate?.takeIf{before!=null && before.stage==it.stage && before.label==it.label && abs(it.x-before.x)<.035f && abs(it.y-before.y)<.035f}
    }

    fun begin(action:Action):Long {
        check(pending==null && action==previous && action.stage==stage)
        pending=action
        return ++generation
    }
    fun finish(token:Long,ok:Boolean,now:Long){
        val action=pending?:return
        if(token!=generation)return
        pending=null;previous=null;earliestFrame=now
        if(!ok)return
        lastGesture=now
        if(stage==Stage.MAP)destination=action.label
        stage=when(stage){
            Stage.LOBBY->Stage.FLIGHT
            Stage.FLIGHT->Stage.MAP
            Stage.MAP->Stage.CLOSE
            Stage.CLOSE->Stage.JUMP
            Stage.JUMP->Stage.DESCENT
            else->stage
        }
    }
}
