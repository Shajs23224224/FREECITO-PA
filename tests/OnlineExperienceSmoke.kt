package com.omega.ai.game
import com.omega.vision.*
fun main(){
    val blank=ExperienceScores()
    val good=(1..6).fold(blank){a,_->a.observe(true)}
    check(good.estimate()>blank.estimate() && good.explore()<blank.explore())
    check(ExperienceScores.read(good.encode())==good && ExperienceScores.read("NaN,2")==blank)
    check(good.observe(false).estimate()<good.estimate())
    val px=IntArray(64*64){i->val x=i%64;val y=i/64;if(x in 12..28 && y in 36..52 && (x*31+y*17+x*y)%11<5)0xffffff else 0}
    val icon=IconMatch(HudIcon.MOVE,20f/64,44f/64,.125f,.125f,1f)
    val learned=checkNotNull(StickPrototype.sample(px,64,64,icon))
    val restored=checkNotNull(StickPrototype.decode(learned.encode()))
    check(restored.locate(px,64,64)?.x==icon.x)
    check(restored.locate(IntArray(4096),64,64)==null)
    println("PASS contextual evidence, checkpoint, exploration, joystick recovery and absent control")
}
