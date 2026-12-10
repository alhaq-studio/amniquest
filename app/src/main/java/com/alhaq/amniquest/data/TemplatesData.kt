package com.alhaq.amniquest.data

import kotlinx.serialization.Serializable
import com.alhaq.amniquest.data.DayOfWeek
import com.alhaq.amniquest.data.json
import com.alhaq.amniquest.data.quest.ai.snap.AiSnap
import com.alhaq.amniquest.data.quest.focus.DeepFocus
import com.alhaq.amniquest.data.quest.health.HealthQuest
import com.alhaq.amniquest.data.quest.shield.AmniShieldQuestConfig
import com.alhaq.amniquest.data.quest.writing.WritingReflectionConfig

@Serializable
data class Template(
    val name: String,
    val description: String,
    val requirements: String,
    val color: String,
    val integration: IntegrationId,
    val category: String,
    val id: String,
    val setupLink:String? = null,
    val isFeatured: Boolean? = false,
    val selectableVerification: Boolean = false,
    val twoMinVersion: String? = null,
    val cueText: String? = null
)

@Serializable
data class TemplateContent(
    val content: String,
    val variableTypes: MutableList<TemplateVariable> = mutableListOf(),
    val questExtraVariableDeclaration: MutableList<VariableName> = mutableListOf(),
    val requirements: String,
    val basicQuest: CommonQuestInfo = CommonQuestInfo(),
    val questExtra: AllQuestsWrapper = AllQuestsWrapper(),
    val selectableVerification: Boolean = false
)

@Serializable
enum class VariableType{
    daysOfWeek,date,timeRange,text,number,appSelector
}

@Serializable
enum class VariableName(val types: VariableType,val default: String,val label : String, val setter: (AllQuestsWrapper, Map<String,String>,String) -> AllQuestsWrapper = {x,_ ,_-> x }){
    selected_days(VariableType.daysOfWeek,json.encodeToString(DayOfWeek.entries.toSet()),"Which Days?"),
    auto_destruct(VariableType.date,"9999-06-21","End Date"),
    time_range(VariableType.timeRange,"[0,24]", "Time Range"),
    questTitle(VariableType.text, "", "Quest Title"),

    //AiSnap Vars
    feature1(VariableType.text, "", "Feature",{ wrapper, values,name ->
        if (wrapper.AiSnap.features.isNotEmpty()) {
            wrapper.AiSnap.features[0] = wrapper.AiSnap.features[0].replace(name, values[name]!!)
        }
        wrapper
    }),
    feature2(VariableType.text, "", "Feature",{ wrapper, values,name ->
        if (wrapper.AiSnap.features.size > 1) {
            wrapper.AiSnap.features[1] = wrapper.AiSnap.features[1].replace(name, values[name]!!)
        }
        wrapper
    }),
    taskDescription(VariableType.text,"","Photo Target",{ wrapper, values, name ->
        val desc = values[name]
        if (!desc.isNullOrBlank() && desc != "Not set") {
            wrapper.copy(AiSnap = wrapper.AiSnap.copy(taskDescription = desc))
        } else {
            wrapper
        }
    }),

    // Writing Reflection vars
    reflectionPrompt(VariableType.text, "", "Reflection Prompt", { wrapper, values, name ->
        val p = values[name]
        if (!p.isNullOrBlank() && p != "Not set") {
            wrapper.copy(WritingReflection = wrapper.WritingReflection.copy(prompt = p))
        } else {
            wrapper
        }
    }),
    minWordCount(VariableType.number, "15", "Minimum Words", { wrapper, values, name ->
        val count = values[name]?.toIntOrNull()?.coerceIn(1, 500)
        if (count != null) {
            wrapper.copy(WritingReflection = wrapper.WritingReflection.copy(minWordCount = count))
        } else {
            wrapper
        }
    }),

    //Deep Focus vars
    initialFocusGoal(VariableType.number,"0","Initial Goal in Minutes",{ wrapper,values,name ->
        wrapper.DeepFocus.focusTimeConfig.initialTime = values[name]!!
        wrapper.DeepFocus.nextFocusDurationInMillis = wrapper.DeepFocus.focusTimeConfig.initialTimeInMs
        wrapper
    }),
    incrementFocusGoalBy(VariableType.number,"0","Increment By in Minutes", {wrapper, values,name ->
        wrapper.DeepFocus.focusTimeConfig.incrementTime = values[name]!!
        wrapper
    }),
    finalFocusGoal(VariableType.number,"0","Final Goal in Hours",{wrapper, values,name ->
        if(wrapper.DeepFocus.focusTimeConfig.initialTime.toInt()>values[name]!!.toInt()){
            wrapper.DeepFocus.focusTimeConfig.finalTime = wrapper.DeepFocus.focusTimeConfig.initialTime
            wrapper
        }else {
            wrapper.DeepFocus.focusTimeConfig.finalTime = values[name]!!
            wrapper
        }
    }),
    unrestrictedApps(VariableType.appSelector,"[]","Unrestricted Apps",{wrapper, values,name ->
        wrapper.DeepFocus.unrestrictedApps = json.decodeFromString<Set<String>>(values[name]!!)
        wrapper
    }),

    //  Health connect vars
    initialHealthGoal(VariableType.number,"0","Initial Goal",{ wrapper,values,name ->
        wrapper.HealthConnect.healthGoalConfig.initial = values[name]!!.toInt()
        wrapper.HealthConnect.nextGoal = wrapper.HealthConnect.healthGoalConfig.initial
        wrapper
    }),
    incrementHealthGoalBy(VariableType.number,"0","Increment By", {wrapper, values,name ->
        wrapper.HealthConnect.healthGoalConfig.increment = values[name]!!.toInt()
        wrapper
    }),
    finalHealthGoal(VariableType.number,"0","Final Goal",{wrapper, values,name ->
        if(wrapper.HealthConnect.healthGoalConfig.initial>values[name]!!.toInt()){
            wrapper.HealthConnect.healthGoalConfig.final = wrapper.HealthConnect.healthGoalConfig.initial
            wrapper
        }else {
            wrapper.HealthConnect.healthGoalConfig.final = values[name]!!.toInt()
            wrapper
        }
    }),



}
@Serializable
data class TemplateVariable(
    val name: String,
    val type: VariableType,
    val label: String,
    val default: String? = null
){
    fun getDefaultValue():String{
        if(default!= null) return default
        return when(type) {
            VariableType.daysOfWeek -> json.encodeToString(DayOfWeek.entries.toSet())
            VariableType.date -> "9999-06-21"
            VariableType.timeRange -> "[0,24]"
            VariableType.text -> label
            VariableType.number -> "0"
            VariableType.appSelector -> "[]"
        }
    }
}
fun convertToTemplate(variable: VariableName): TemplateVariable {
    return TemplateVariable(variable.name,variable.types,variable.label,variable.default)
}
@Serializable
data class AllQuestsWrapper(
    val AiSnap: AiSnap = AiSnap(),
    val DeepFocus: DeepFocus = DeepFocus(),
    val HealthConnect: HealthQuest = HealthQuest(),
    val AmniShield: AmniShieldQuestConfig = AmniShieldQuestConfig(),
    val WritingReflection: WritingReflectionConfig = WritingReflectionConfig()
) {
    fun getQuestJson(type: IntegrationId):String{
        return when(type){
            IntegrationId.DEEP_FOCUS -> {
                json.encodeToString<DeepFocus>(this.DeepFocus)
            }

            IntegrationId.HEALTH_CONNECT -> {
                json.encodeToString<HealthQuest>(this.HealthConnect)
            }

            IntegrationId.SWIFT_MARK -> {
                "{}"
            }

            IntegrationId.WRITING_REFLECTION -> {
                json.encodeToString<WritingReflectionConfig>(this.WritingReflection)
            }

            IntegrationId.EXTERNAL_INTEGRATION,
            IntegrationId.AI_SNAP -> {
                json.encodeToString<AiSnap>(this.AiSnap)
            }

            IntegrationId.AMNI_SHIELD -> {
                json.encodeToString<AmniShieldQuestConfig>(this.AmniShield)
            }
        }
    }
}
