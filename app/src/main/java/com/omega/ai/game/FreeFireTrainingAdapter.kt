package com.omega.ai.game
import android.app.Activity
import android.os.SystemClock
import com.omega.ai.accessibility.TouchBridge
import com.omega.ai.SessionDiagnostics
import com.omega.core.executive.*
import com.omega.core.release.TouchRequest
import com.omega.vision.*

/** Screen-derived hypotheses only; no fixed HUD coordinates. */
internal class FreeFireTrainingAdapter(private val prefs:android.content.SharedPreferences):AuthorizedGameAdapter,GamePort{
    override val title="Free Fire — control automático"
    override val memoryScope="freefire:auto-hud:v2"
    @Volatile var matchMode=true
        private set
    override val scope=memoryScope
    override val commandPort:GamePort get()=this
    override val accessibilityTestPackage=FreeFireLauncher.PACKAGE
    @Volatile private var active=true
    @Volatile private var foreground=false
    @Volatile private var verifiedAt=-1L
    @Volatile private var controlAt=-1L
    private var lastOcr=-1L
    private var lastHud=-1L
    private var lastMarker:String?=null
    private var consecutive=0
    private var state:GameState?=null
    private var frameNs=-1L
    private var signature:FloatArray?=null
    private var noise=0f
    private val planner=HudPlanner(HudIcon.MOVE,HudIcon.JUMP,HudIcon.HEAL,
        listOf(HudIcon.MOVE,HudIcon.SPRINT,HudIcon.JUMP,HudIcon.CROUCH,HudIcon.PRONE))
    private val inventoryPattern=Regex("""(?:mochila|backpack)\s*(\d{1,3})\s*/\s*(\d{1,3})""")
    private val promptNames=mapOf("recoger" to HudIcon.PICKUP,"pick up" to HudIcon.PICKUP,"equipar" to HudIcon.EQUIP,"equip" to HudIcon.EQUIP,"interactuar" to HudIcon.INTERACT,"interact" to HudIcon.INTERACT)
    private fun explicitEffect(kind:HudIcon)=when(kind){
        HudIcon.EQUIP->effectWords.any{it=="equipado"||it=="equipped"}
        HudIcon.INTERACT->effectWords.any{it=="interaccion completada"||it=="interaction complete"}
        else->false
    }
    private val route=RouteMemory()
    private val prompts=IconTracker()
    private val completedPrompts=mutableSetOf<HudIcon>()
    private var promptIcons=emptyMap<HudIcon,IconMatch>()
    private var inventory:Resource?=null
    private var effectWords=emptySet<String>()
    private var lowReadings=0
    private var goalReason="Buscando una referencia estable"
    private fun trials(key:String)=ExperienceScores.read(prefs.getString("trial_$key",null))
    private var observations=prefs.getLong("learning_events",0L)
    private val matchPlan=MatchPlan{place->
        val prior=trials("drop_$place")
        .65f*(prior.estimate()-.5f)+prior.explore()-.12f
    }
    private var landingUntil=-1L
    private var previousLocality:String?=null
    private var stickSample:StickPrototype?=null
    private fun learn(keys:List<String>,success:Boolean,stick:StickPrototype?=null){
        val edit=prefs.edit()
        for(key in keys)edit.putString("trial_$key",trials(key).observe(success).encode())
        if(stick!=null)edit.putString("stick_descriptor",stick.encode())
        observations++
        edit.putLong("learning_events",observations).apply()
        SessionDiagnostics.event("aprendizaje","muestra=$observations resultado=$success contexto="+keys.last(),true)
    }
    private fun contextKey(kind:HudIcon,landmark:Boolean)=memoryKey(kind,landmark)+"_"+(if(route.recovering())"recover" else "normal")+"_"+when{
        health==null->"hp_unknown"
        health!!<.45f->"hp_low"
        else->"hp_ok"
    }
    private var planned:MatchPlan.Action?=null
    private var matchDelivery=false
    private var issued=0
    private val contextActions=listOf(HudIcon.PICKUP,HudIcon.EQUIP,HudIcon.INTERACT)
    private val approachLabels=setOf("bench","chair","table","dining table","potted plant","fire hydrant","stop sign")
    private fun memoryKey(kind:HudIcon,landmark:Boolean)="${kind.name}_${if(landmark) "route" else "free"}"
    private fun score(kind:HudIcon,landmark:Boolean)=prefs.getFloat(memoryKey(kind,landmark),.5f)
    private fun reason(kind:HudIcon?,now:Long)=when {
        kind==HudIcon.HEAL -> "Pauso la ruta para recuperar salud"
        kind in contextActions -> "Control contextual estable en dos lecturas"
        route.paused(now) -> "Ruta repetida sin progreso; observo antes de reintentar"
        kind==HudIcon.MOVE&&route.visible(now)&&!route.recovering()&&route.heading()!=0 -> "Centro la referencia antes de avanzar"
        kind==HudIcon.MOVE&&route.visible(now) -> "Me acerco a la referencia visual ${route.target()}"
        route.recovering() -> "Cambio la maniobra tras un efecto sin confirmar"
        kind==null -> "Espero evidencia o un control disponible"
        else -> "Exploro con los controles visibles"
    }
    private var lastMessage="Esperando el juego"
    private val tracker=IconTracker()
    private var icons=emptyMap<HudIcon,IconMatch>()
    private var lastReceipt:Receipt?=null
    private var receiptKind:HudIcon?=null
    private var stateSeq=-1L
    private var health:Float?=null
    private var medkits:Int?=null
    private data class Pending(val command:Command,val kind:HudIcon,val before:FloatArray,val threshold:Float,val beforeHealth:Float?,val target:Long,val area:Float,val startX:Float,val alignGoal:Boolean,val inventoryBefore:Int?,val landmark:Boolean,val contextKey:String,val stick:StickPrototype?,var deliveredAt:Long?=null,var failed:Boolean=false,var panFrames:Int=0,var changes:Int=0,var lastFrame:Long=-1)
    private var pending:Pending?=null
    fun live()=active
    fun matches(w:Int,h:Int)=w>h&&h>0&&w.toFloat()/h in 1.1f..3.5f
    override fun launch(activity:Activity){check(FreeFireLauncher.open(activity))}
    override fun captureScopeConfirmed()=active&&foreground
    override fun accessibilityTestScopeConfirmed():Boolean{
        val now=SystemClock.elapsedRealtimeNanos()
        return active&&foreground&&verifiedAt>=0&&now-verifiedAt in 0..2_500_000_000L&&controlAt>=0&&now-controlAt in 0..1_500_000_000L
    }
    fun currentControlObservationNs():Long?=controlAt.takeIf{accessibilityTestScopeConfirmed()&&it>=0}
    override fun authorized()=active&&foreground
    @Synchronized fun status()=lastMessage+" · experiencias "+observations
    @Synchronized fun foreground(value:Boolean){
        foreground=value
        if(!value){landingUntil=-1;previousLocality=null;stickSample=null;matchPlan.invalidate();planned=null;matchDelivery=false;planner.clear();route.resetView();prompts.clear();completedPrompts.clear();promptIcons=emptyMap();lowReadings=0;inventory=null;effectWords=emptySet();signature=null;noise=0f;verifiedAt=-1;controlAt=-1;consecutive=0;lastMarker=null;state=null;pending=null;tracker.clear();icons=emptyMap();health=null;medkits=null;lastReceipt=null;receiptKind=null;lastMessage="Fuera del juego · gestos desactivados"}
    }
    @Synchronized fun frame(ts:Long,values:FloatArray){
        if(!active||!foreground||ts<=frameNs||values.size!=64)return
        if(pending==null)signature?.let{old->TrainingObservation.difference(old,values)?.let{noise=.8f*noise+.2f*it}}
        frameNs=ts;signature=values.copyOf()
        val p=pending
        if(p!=null&&p.deliveredAt?.let{ts>it}==true&&ts>p.lastFrame){
            p.lastFrame=ts
            p.panFrames=if(RouteMemory.lateralShift(p.before,values))p.panFrames+1 else 0
            val d=TrainingObservation.difference(p.before,values)
            if(d!=null&&d>=p.threshold)p.changes++ else p.changes=0
        }
    }
    private fun ingestMatch(s:VisionSnapshot,now:Long){
        val raw=s.hud?.value?.icons?.size?:0
        val waiting=if(matchPlan.stage==MatchPlan.Stage.LOBBY)"Leyendo pantalla" else matchPlan.status
        lastMessage="$waiting · HUD $raw detectados, ${icons.size} estables · OCR ${s.ocrStatus}"
        val text=s.text?:return
        if(text.frameNs<=lastOcr)return
        lastOcr=text.frameNs
        if(matchDelivery)return
        planned=null
        controlAt=-1;verifiedAt=-1
        if(now-lastOcr !in 0..1_500_000_000L)return
        val lines=text.value.mapNotNull{l->l.box?.let{b->HudLine(l.text,(b.left+b.right)/2,(b.top+b.bottom)/2)}}
        val stick=icons[HudIcon.MOVE]?.takeIf{now-lastHud in 0..1_500_000_000L}?.let{floatArrayOf(it.x,it.y,it.radiusX,it.radiusY)}
        planned=matchPlan.observe(lastOcr,lines,stick)
        if(planned!=null){controlAt=lastOcr;verifiedAt=lastOcr}
        if(planned!=null)lastMessage=matchPlan.status
    }

    @Synchronized fun executeMatch(){
        val action=planned?:return
        if(!matchMode||matchDelivery||!accessibilityTestScopeConfirmed())return
        planned=null
        val token=matchPlan.begin(action)
        matchDelivery=true
        fun finish(ok:Boolean){
            synchronized(this){
                matchPlan.finish(token,ok,SystemClock.elapsedRealtimeNanos())
                matchDelivery=false
                lastMessage=matchPlan.status
                SessionDiagnostics.event("partida","gesto "+action.stage.name+" entregado="+ok+" destino="+matchPlan.destination,true)
            }
        }
        val duration=if(action.stage==MatchPlan.Stage.DESCENT)350L else 85L
        if(!TouchBridge.submit(TouchRequest(action.x,action.y,action.endX,action.endY,duration,SystemClock.elapsedRealtime()),::finish))finish(false)
    }
    @Synchronized fun ingest(s:VisionSnapshot){
        if(!active||!foreground)return
        val now=SystemClock.elapsedRealtimeNanos()
        val hud=s.hud
        if(hud!=null && hud.frameNs>lastHud){
            lastHud=hud.frameNs
            icons=tracker.update(lastHud,hud.value.icons)
            stickSample=hud.value.stickSample?.takeIf{it.icon==icons[HudIcon.MOVE]}
        }
        val stable=now-lastHud in 0..1_500_000_000L && (HudIcon.MOVE in icons || icons.size>=2)
        if(matchMode){
            val words=s.text?.takeIf{now-it.frameNs in 0..2_500_000_000L}?.value.orEmpty().map{TrainingObservation.normalize(it.text)}
            if(matchDelivery || !matchPlan.canJoinGround(stable,words)){
                ingestMatch(s,now);return
            }
            if(matchPlan.destination!=null && matchPlan.stage in setOf(MatchPlan.Stage.DESCENT,MatchPlan.Stage.DONE))landingUntil=now+12_000_000_000L
            planned=null;matchPlan.invalidate();matchMode=false
            lastOcr=-1;verifiedAt=-1;controlAt=-1
            SessionDiagnostics.event("adapter","ground_hud_acquired",true)
        }
        verifiedAt=if(stable)lastHud else -1L
        controlAt=verifiedAt
        val tracks=s.tracks?.takeIf{now-it.frameNs in 0..1_000_000_000L}
        if(tracks!=null && verifiedAt>=0 && now-verifiedAt in 0..2_500_000_000L){
            val candidates=tracks.value.filter{route.eligible(it.id,tracks.frameNs) && it.seenNs==tracks.frameNs && it.detection.score>=.7f && it.detection.label.lowercase() in approachLabels}
            val ref=candidates.firstOrNull{it.id==route.target()}?:candidates.maxByOrNull{
                val b=it.detection.box
                RouteMemory.rank(it.detection.score,(b.left+b.right)/2,(b.right-b.left)*(b.bottom-b.top))
            }
            if(ref!=null){
                val box=ref.detection.box
                route.observe(ref.id,(box.left+box.right)/2,(box.right-box.left)*(box.bottom-box.top),tracks.frameNs)
            } else route.missing(tracks.frameNs)
        }
        val t=s.text
        if(t!=null&&t.frameNs>lastOcr){
            val prev=lastOcr;lastOcr=t.frameNs
            val lines=t.value.mapNotNull{line->line.box?.let{b->HudLine(line.text,(b.left+b.right)/2,(b.top+b.bottom)/2)}}
            val fresh=now-t.frameNs in 0..2_500_000_000L
            if(landingUntil>=now && fresh && stable){
                val locality=matchPlan.visibleLocality(lines.map{it.copy(text=TrainingObservation.normalize(it.text))})
                if(locality!=null&&locality==previousLocality && prev>=0 && lastOcr-prev<=3_000_000_000L){
                    val destination=matchPlan.destination
                    if(destination!=null)learn(listOf("drop_$destination"),locality==destination)
                    landingUntil=-1
                }
                previousLocality=locality
            }else previousLocality=null
            health=if(fresh)TrainingObservation.health(lines) else null
            lowReadings=if(fresh&&health?.let{it<.45f}==true&&prev>=0&&lastOcr-prev<=2_500_000_000L)(lowReadings+1).coerceAtMost(2) else if(health?.let{it<.45f}==true)1 else 0
            val words=if(fresh&&stable)lines.map{TrainingObservation.normalize(it.text)} else emptyList()
            effectWords=words.toSet()
            inventory=words.mapNotNull{inventoryPattern.matchEntire(it)}.mapNotNull{
                val count=it.groupValues[1].toInt();val capacity=it.groupValues[2].toInt()
                if(count<=capacity)Resource("pack",count,capacity) else null
            }.distinct().singleOrNull()
            val controls=if(words.isEmpty())emptyList() else lines.mapNotNull{line->
                val kind=promptNames[TrainingObservation.normalize(line.text)]?:return@mapNotNull null
                if(line.x !in 0.05f..0.95f || line.y !in 0.08f..0.92f)return@mapNotNull null
                IconMatch(kind,line.x,line.y,.02f,.03f,1f)
            }
            completedPrompts.retainAll(controls.map{it.kind}.toSet())
            promptIcons=prompts.update(t.frameNs,controls)
            medkits=if(fresh)icons[HudIcon.HEAL]?.let{TrainingObservation.medkits(lines,it.x,it.y,it.radiusX,it.radiusY)} else null
        }
        if(now-lastOcr !in 0..2_500_000_000L){
            health=null;medkits=null;lowReadings=0;inventory=null;effectWords=emptySet();promptIcons=emptyMap()
        }
        if(!stable){
            state=null;TouchBridge.disarm()
            lastMessage="En tierra · HUD "+(hud?.value?.icons?.size?:0)+" detectados, "+icons.size+" estables · "+s.hudStatus
            SessionDiagnostics.event("adapter","waiting_hud "+lastMessage)
            return
        }
        val p=pending
        if(p!=null){
            val delivered=p.deliveredAt
            val healed=p.kind==HudIcon.HEAL&&p.beforeHealth!=null&&health?.let{it>p.beforeHealth+.01f}==true&&delivered!=null&&lastOcr>delivered
            val aligned=p.alignGoal&&delivered!=null&&p.changes>=2&&route.aligned(p.target,p.startX,delivered)
            val changed=p.kind==HudIcon.MOVE&&p.changes>=2&&p.panFrames<2&&delivered!=null&&route.progressed(p.target,p.area,delivered)
            val contextEffect=delivered!=null&&lastOcr>delivered&&when(p.kind){
                HudIcon.PICKUP->inventory?.let{p.inventoryBefore!=null&&it.count>p.inventoryBefore}==true
                else->explicitEffect(p.kind)
            }
            val outcome=when{p.failed->Outcome.FAILURE;healed||aligned||changed||contextEffect->Outcome.SUCCESS;delivered!=null&&now-delivered>route.window(p.kind.name)->Outcome.UNKNOWN;else->null}
            if(outcome!=null){
                val elapsed=delivered?.let{now-it}?:0L
                if(aligned)route.recordAlignment()
                if(contextEffect)completedPrompts.add(p.kind)
                if(p.kind==HudIcon.MOVE)route.remember(signature)
                route.result(p.kind.name,outcome==Outcome.SUCCESS,outcome==Outcome.UNKNOWN,elapsed,now)
                if(outcome!=Outcome.UNKNOWN){
                    val success=outcome==Outcome.SUCCESS
                    learn(listOf("action_"+p.kind.name,p.contextKey),success,if(success && (aligned||changed))p.stick else null)
                }
                val cause=when{
                    p.failed->"entrega rechazada"
                    aligned->"referencia centrada en dos observaciones"
                    outcome==Outcome.SUCCESS->"efecto observado"
                    p.kind !in icons && p.kind !in promptIcons->"control desaparecido"
                    p.panFrames>=2->"desplazamiento lateral de la imagen; posible giro"
                    p.kind==HudIcon.MOVE && p.changes>=2->"escena cambió sin aproximación verificable"
                    else->"sin evidencia suficiente al vencer la espera"
                }
                SessionDiagnostics.event("resultado","$cause · "+route.summary(),true)
                planner.record(p.kind,outcome==Outcome.SUCCESS,now)
                lastReceipt=Receipt(p.command.id,outcome,if(changed||aligned).1f else null,continueAfterUnknown=delivered!=null)
                receiptKind=p.kind;pending=null
                SessionDiagnostics.event("adapter","effect "+p.kind.name+" "+outcome.name,true)
            }
        }
        val seq=maxOf(lastOcr,lastHud,frameNs,tracks?.frameNs?:-1L)
        if(seq<=stateSeq)return
        stateSeq=seq
        val options=icons+promptIcons.filterKeys{it !in completedPrompts && now-lastOcr in 0..1_500_000_000L}
        val needsHeal=lowReadings>=2&&(medkits?:0)>0
        val fallback=planner.choose(icons.keys,needsHeal,now)
        val landmark=route.visible(now)
        fun utility(kind:HudIcon):Float{
            val priority=when{
                kind==HudIcon.HEAL -> if(needsHeal)100 else return -1f
                route.paused(now) -> return -1f
                kind==HudIcon.PICKUP -> if(inventory?.let{it.count<it.desired}==true)80 else return -1f
                kind in contextActions -> if(!explicitEffect(kind))80 else return -1f
                route.recovering()&&kind==fallback -> 75
                kind==HudIcon.MOVE&&landmark -> 70
                kind==fallback -> 41
                else -> 40
            }
            val history=trials(contextKey(kind,landmark))
            val general=trials("action_"+kind.name).estimate(score(kind,landmark))
            return priority+8f*(history.estimate(general)+history.explore())
        }
        val choice=if(pending==null)options.keys.filter{planner.ready(it,options.keys,now)&&utility(it)>=0}.maxByOrNull{utility(it)} else null
        goalReason=reason(choice,now)
        val offers=choice?.let{listOf(Offer(it.name.lowercase(java.util.Locale.ROOT),when(it){
            HudIcon.HEAL->Family.HEAL
            HudIcon.PICKUP->Family.COLLECT
            HudIcon.EQUIP->Family.EQUIP
            HudIcon.INTERACT->Family.USE
            else->Family.EXPLORE
        },resource=if(it==HudIcon.PICKUP)"pack" else null,virtualOnly=true,observedPrompt=it in contextActions))}?:emptyList()
        val combat=if(choice==HudIcon.HEAL||pending?.kind==HudIcon.HEAL||lastReceipt!=null&&receiptKind==HudIcon.HEAL)CombatContext(true,health,null,null,null,null,medkits,null,.8f) else null
        state=GameState(scope,seq,controlAt,listOfNotNull(inventory),offers,lastReceipt,combat)
        lastMessage=if(pending==null)goalReason+" · "+(choice?.name?:"observando") else "Observando efecto de "+pending?.kind
        SessionDiagnostics.event("adapter",if(pending==null)"offer_ready "+choice?.name+" "+goalReason else "pending_effect")
    }
    @Synchronized override fun observe():GameState? {
        val current=state?.takeIf{accessibilityTestScopeConfirmed()}?:return null
        if(current.receipt!=null){lastReceipt=null;receiptKind=null}
        return current
    }
    @Synchronized override fun submit(command:Command):Boolean{
        val now=SystemClock.elapsedRealtimeNanos();val current=state?:return false;val before=signature?:return false
        if(!accessibilityTestScopeConfirmed()||pending!=null||command.scope!=scope||command.sequence!=current.sequence||command.expiresNs<=now||now-current.observedNs !in 0..1_500_000_000L||now-frameNs !in 0..1_000_000_000L||current.offers.none{it.id==command.offerId}){SessionDiagnostics.event("adapter","submit_rejected_scope_sequence_or_freshness",true);return false}
        val kind=HudIcon.values().firstOrNull{it.name.equals(command.offerId,true)}?:return false
        val icon=icons[kind]?:promptIcons[kind]?.takeIf{now-lastOcr in 0..1_500_000_000L}?:return false
        if(kind==HudIcon.HEAL&&(health==null||health!!>=.45f||(medkits?:0)<=0))return false
        val gesture=HudActionPolicy.gesture(icon,if(kind==HudIcon.MOVE&&route.visible(now)&&!route.recovering())route.heading() else planner.direction())?:run{planner.record(kind,false,now);return false}
        val p=Pending(command,kind,before.copyOf(),maxOf(.045f,noise*3f+.02f),health,if(route.visible(now))route.target() else -1L,route.area(),route.center(),kind==HudIcon.MOVE&&route.visible(now)&&!route.recovering()&&route.heading()!=0,inventory?.count,route.visible(now),contextKey(kind,route.visible(now)),if(kind==HudIcon.MOVE)stickSample else null)
        pending=p;lastReceipt=null;receiptKind=null
        val ok=TouchBridge.submit(TouchRequest(gesture.x,gesture.y,gesture.endX,gesture.endY,gesture.durationMs,SystemClock.elapsedRealtime())){success->
            synchronized(this){if(pending===p){if(success){
                p.deliveredAt=SystemClock.elapsedRealtimeNanos()
                if(kind==HudIcon.MOVE)route.deliveredMove(p.target)
            } else p.failed=true}}
        }
        if(!ok){route.result(kind.name,false,false,0L,now);planner.record(kind,false,now);pending=null;SessionDiagnostics.event("adapter","touch_bridge_rejected",true);return false}
        issued++;SessionDiagnostics.event("adapter","gesture_queued "+kind.name+" count=$issued",true);lastMessage="Gesto solicitado: "+kind.name;return true
    }
    @Synchronized override fun stop(){if(!active)return
        pending?.let{p->
            val elapsed=p.deliveredAt?.let{SystemClock.elapsedRealtimeNanos()-it}?:0L
            route.result(p.kind.name,false,true,elapsed,SystemClock.elapsedRealtimeNanos())
            SessionDiagnostics.event("resultado","sesión terminada antes de verificar el gesto",true)
        }
        val summary=route.summary()
        SessionDiagnostics.event("sesion_ia","actual $summary · anterior "+prefs.getString("last_summary","sin sesión previa"),true)
        if(issued>0)prefs.edit().putString("last_summary",summary).apply()
        active=false;foreground=false;verifiedAt=-1;controlAt=-1;state=null;pending=null;tracker.clear();icons=emptyMap();lastMessage="Sesión detenida";TouchBridge.disarm()}
}
