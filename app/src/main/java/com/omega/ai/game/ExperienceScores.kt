package com.omega.ai.game

import kotlin.math.sqrt

/** Discounted success/failure counts. Missing or ambiguous outcomes do not create trials. */
internal data class ExperienceScores(val wins:Float=0f,val losses:Float=0f){
    val count get()=wins+losses
    fun observe(success:Boolean)=ExperienceScores(.985f*wins+(if(success)1f else 0f),.985f*losses+(if(success)0f else 1f))
    fun estimate(prior:Float=.5f)=(wins+4f*prior)/(count+4f)
    fun explore()=.12f/sqrt(1f+count)
    fun encode()="$wins,$losses"
    companion object{
        fun read(value:String?):ExperienceScores{
            val pair=value?.split(",")?:return ExperienceScores()
            if(pair.size!=2)return ExperienceScores()
            val numbers=pair.map{it.toFloatOrNull()?.takeIf{n->n.isFinite()&&n in 0f..100f}?:return ExperienceScores()}
            return ExperienceScores(numbers[0],numbers[1])
        }
    }
}
