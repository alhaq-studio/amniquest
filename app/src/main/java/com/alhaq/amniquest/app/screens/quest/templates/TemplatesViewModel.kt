package com.alhaq.amniquest.app.screens.quest.templates

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.alhaq.amniquest.backed.repositories.QuestRepository
import com.alhaq.amniquest.backed.repositories.UserRepository
import com.alhaq.amniquest.core.core.utils.managers.QuestBlockScope
import com.alhaq.amniquest.data.BaseIntegrationId
import com.alhaq.amniquest.data.CommonQuestInfo
import com.alhaq.amniquest.data.DayOfWeek
import com.alhaq.amniquest.data.Template
import com.alhaq.amniquest.data.TemplateContent
import com.alhaq.amniquest.data.VariableName
import com.alhaq.amniquest.data.convertToTemplate
import com.alhaq.amniquest.data.json
import com.alhaq.amniquest.data.toAdv
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class TemplatesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val questRepository: QuestRepository,
    userRepository: UserRepository
) : ViewModel() {

    private val _template = MutableStateFlow<List<Template>>(emptyList())
    val template: StateFlow<List<Template>> = _template.asStateFlow()

    val isAnonymous = userRepository.userInfo.isAnonymous
    val userCreatedOn = userRepository.userInfo.getCreatedOnString()
    val username = userRepository.userInfo.username

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _showLoginDialog = MutableStateFlow(false)
    val showLoginDialog: StateFlow<Boolean> = _showLoginDialog.asStateFlow()

    private val _questList = MutableStateFlow<List<CommonQuestInfo>>(emptyList())
    val questList: StateFlow<List<CommonQuestInfo>> = _questList.asStateFlow()

    var selectedTemplate: Template? = null
        private set
    var selectedTemplateContent: MutableStateFlow<TemplateContent?> = MutableStateFlow(null)
        private set
    var variableValues: MutableStateFlow<Map<String, String>> = MutableStateFlow(emptyMap())
        private set

    // Axis A — Selectable Verification Method state
    val selectedVerification = MutableStateFlow(BaseIntegrationId.SWIFT_MARK)
    val writingPrompt = MutableStateFlow("")
    val writingMinWords = MutableStateFlow(15)
    val aiSnapDescription = MutableStateFlow("")

    // Schedule & Daily Shift state (minute precision)
    val startMinuteOfDay = MutableStateFlow(0)
    val endMinuteOfDay = MutableStateFlow(1440)
    val dailyWindowShiftMinutes = MutableStateFlow(0)
    val targetStartMinuteOfDay = MutableStateFlow<Int?>(null)

    // Axis B — Locking / Blocking Enforcement state
    val isHardLock = MutableStateFlow(false)
    val blockScope = MutableStateFlow(QuestBlockScope.DISTRACTIONS_ONLY)
    val customBlockedPackages = MutableStateFlow<Set<String>>(emptySet())
    val focusDurationMinutes = MutableStateFlow(0)
    val focusDailyDeltaMinutes = MutableStateFlow(0)
    val focusTargetMinutes = MutableStateFlow(0)

    private val categoryOrder = listOf(
        "Faith & Reflection",
        "Focus & Digital Detox",
        "Mind & Learning",
        "Body & Health",
        "Daily Rhythm & Home"
    )

    val categories: StateFlow<List<String>> = template.map { list ->
        list.map { it.category }.distinct().sortedBy { cat ->
            val idx = categoryOrder.indexOf(cat)
            if (idx >= 0) idx else Int.MAX_VALUE
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredActivities: StateFlow<List<Template>> = combine(
        template, searchQuery, selectedCategory
    ) { list, query, category ->
        list.filter { activity ->
            val matchesSearch = query.isBlank() ||
                    activity.name.contains(query, ignoreCase = true) ||
                    activity.integration.label.contains(query, ignoreCase = true) ||
                    activity.description.contains(query, ignoreCase = true) ||
                    activity.category.contains(query, ignoreCase = true)

            val matchesCategory = category == null || activity.category == category

            matchesSearch && matchesCategory
        }.sortedByDescending { it.isFeatured == true }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            loadTemplates()
            questRepository.getAllQuests().collect {
                _questList.value = it
            }
        }
    }

    fun loadTemplates() {
        viewModelScope.launch {
            val response = withContext(Dispatchers.IO) {
                runCatching {
                    context.assets.open("templates/all.json").bufferedReader().use { it.readText() }
                }.getOrNull()
            }
            _template.value = parseActivitiesJson(response ?: "")
            _isLoading.value = false
        }
    }

    fun setVariable(key: String, value: String) {
        variableValues.value = variableValues.value.toMutableMap().also { it[key] = value }
    }

    fun setTimeWindowMinutes(startMin: Int, endMin: Int) {
        startMinuteOfDay.value = startMin.coerceIn(0, 1435)
        endMinuteOfDay.value = endMin.coerceIn(5, 1440)
        setVariable("time_range", json.encodeToString(listOf(startMinuteOfDay.value, endMinuteOfDay.value)))
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun showLoginDialog() {
        _showLoginDialog.value = true
    }

    fun hideLoginDialog() {
        _showLoginDialog.value = false
    }

    fun areAllVariablesFilled(): Boolean {
        return selectedTemplateContent.value?.questExtraVariableDeclaration?.all { variable ->
            val value = variableValues.value[variable.name]
            !value.isNullOrBlank() && value != "Not set"
        } == true
    }

    fun selectTemplate(template: Template) {
        selectedTemplate = template
        selectedTemplateContent.value = null
        variableValues.value = mutableMapOf()
        viewModelScope.launch {
            _isLoading.value = true
            val response = withContext(Dispatchers.IO) {
                runCatching {
                    context.assets.open("templates/${template.id}.json").bufferedReader().use { it.readText() }
                }.getOrNull()
            } ?: ""
            if (response.isNotEmpty()) {
                try {
                    val data = json.decodeFromString<TemplateContent>(response)
                    val base = data.basicQuest

                    val initStartMin = (base.startMinuteOfDay ?: (base.time_range.getOrElse(0) { 0 } * 60))
                        .coerceIn(0, 1435)
                    val initEndMin = (base.endMinuteOfDay ?: (base.time_range.getOrElse(1) { 24 } * 60))
                        .coerceIn(5, 1440)

                    selectedVerification.value = base.integration_id
                    writingPrompt.value = data.questExtra.WritingReflection.prompt.ifBlank {
                        "Write a brief reflection on completing ${base.title}."
                    }
                    writingMinWords.value = data.questExtra.WritingReflection.minWordCount.coerceAtLeast(1)
                    aiSnapDescription.value = data.questExtra.AiSnap.taskDescription.ifBlank {
                        base.title.lowercase()
                    }

                    startMinuteOfDay.value = initStartMin
                    endMinuteOfDay.value = initEndMin
                    dailyWindowShiftMinutes.value = base.dailyWindowShiftMinutes
                    targetStartMinuteOfDay.value = base.targetStartMinuteOfDay

                    isHardLock.value = base.isHardLock
                    blockScope.value = QuestBlockScope.fromString(base.blockScope)
                    customBlockedPackages.value = base.customBlockedPackages
                    focusDurationMinutes.value = base.focusDurationMinutes
                    focusDailyDeltaMinutes.value = base.focusDailyDeltaMinutes
                    focusTargetMinutes.value = base.focusTargetMinutes

                    selectedTemplateContent.value = data
                    VariableName.entries.forEach { variable ->
                        data.variableTypes.add(convertToTemplate(variable))
                        if (data.content.contains("#{${variable.name}}")) {
                            data.questExtraVariableDeclaration.add(variable)
                        }
                        val seededDefault = when (variable) {
                            VariableName.selected_days -> json.encodeToString(
                                base.selected_days.ifEmpty { DayOfWeek.entries.toSet() }
                            )
                            VariableName.auto_destruct -> base.auto_destruct.ifBlank { variable.default }
                            VariableName.time_range -> json.encodeToString(listOf(initStartMin, initEndMin))
                            VariableName.questTitle -> base.title.ifBlank { template.name }
                            VariableName.taskDescription -> aiSnapDescription.value
                            VariableName.reflectionPrompt -> writingPrompt.value
                            VariableName.minWordCount -> writingMinWords.value.toString()
                            else -> variable.default
                        }
                        setVariable(variable.name, seededDefault)
                    }
                } catch (e: Exception) {
                    Log.e("TemplateViewModel", "Error parsing JSON: ${e.message}")
                }
            }
            _isLoading.value = false
        }
    }

    fun addToQuests(onAdded: () -> Unit) {
        Log.d("vars", variableValues.value.toString())
        _isLoading.value = true
        selectedTemplateContent.value?.let { templateData ->
            val currentVars = variableValues.value
            val chosenIntegration = selectedVerification.value
            val chosenStartMin = startMinuteOfDay.value.coerceIn(0, 1435)
            val chosenEndMin = endMinuteOfDay.value.coerceIn(5, 1440)
            val fallbackStartHr = (chosenStartMin / 60).coerceIn(0, 23)
            val fallbackEndHr = if (chosenEndMin >= 1440) 24 else ((chosenEndMin + 59) / 60).coerceIn(1, 24)

            val parsedDays = runCatching {
                json.decodeFromString<Set<DayOfWeek>>(currentVars["selected_days"].orEmpty())
            }.getOrElse { templateData.basicQuest.selected_days.ifEmpty { DayOfWeek.entries.toSet() } }

            val chosenTitle = currentVars["questTitle"]
                ?.takeIf { it.isNotBlank() && it != "Not set" }
                ?: templateData.basicQuest.title

            var templateExtra = templateData.questExtra.copy(
                WritingReflection = templateData.questExtra.WritingReflection.copy(
                    prompt = writingPrompt.value.ifBlank { "Write a brief reflection on completing $chosenTitle." },
                    minWordCount = writingMinWords.value.coerceIn(1, 500)
                ),
                AiSnap = templateData.questExtra.AiSnap.copy(
                    taskDescription = aiSnapDescription.value.ifBlank { templateData.questExtra.AiSnap.taskDescription }
                )
            )

            templateData.questExtraVariableDeclaration.forEach { variable ->
                templateExtra = variable.setter(templateExtra, currentVars, variable.name)
            }

            val finalQuest = templateData.basicQuest.copy(
                id = UUID.randomUUID().toString(),
                title = chosenTitle,
                integration_id = chosenIntegration,
                selected_days = parsedDays,
                auto_destruct = currentVars.getOrDefault("auto_destruct", "9999-06-21"),
                time_range = listOf(fallbackStartHr, fallbackEndHr),
                startMinuteOfDay = chosenStartMin,
                endMinuteOfDay = chosenEndMin,
                dailyWindowShiftMinutes = dailyWindowShiftMinutes.value,
                targetStartMinuteOfDay = if (dailyWindowShiftMinutes.value != 0) targetStartMinuteOfDay.value else null,
                isHardLock = isHardLock.value,
                blockScope = blockScope.value.name,
                customBlockedPackages = customBlockedPackages.value,
                focusDurationMinutes = focusDurationMinutes.value,
                focusDailyDeltaMinutes = focusDailyDeltaMinutes.value,
                focusTargetMinutes = focusTargetMinutes.value,
                quest_json = templateExtra.getQuestJson(chosenIntegration.toAdv()),
                synced = false
            )

            Log.d("Final Data", finalQuest.toString())
            viewModelScope.launch {
                questRepository.upsertQuest(finalQuest)
                withContext(Dispatchers.Main) {
                    _isLoading.value = false
                    onAdded()
                }
            }
        } ?: run {
            _isLoading.value = false
        }
    }

    fun addStarterPack(templateIds: List<String>, onAdded: () -> Unit) {
        _isLoading.value = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                templateIds.forEach { tid ->
                    runCatching {
                        val raw = context.assets.open("templates/$tid.json").bufferedReader().use { it.readText() }
                        val data = json.decodeFromString<TemplateContent>(raw)
                        val base = data.basicQuest
                        if (questRepository.getQuest(base.title) == null) {
                            val quest = base.copy(
                                id = UUID.randomUUID().toString(),
                                quest_json = data.questExtra.getQuestJson(base.integration_id.toAdv()),
                                synced = false,
                                last_updated = System.currentTimeMillis()
                            )
                            questRepository.upsertQuest(quest)
                        }
                    }
                }
            }
            withContext(Dispatchers.Main) {
                _isLoading.value = false
                onAdded()
            }
        }
    }
}

private fun parseActivitiesJson(jsonString: String): List<Template> {
    return try {
        json.decodeFromString<List<Template>>(jsonString)
    } catch (e: Exception) {
        Log.e("SelectFromTemplates", "Failed to parse activities JSON", e)
        emptyList()
    }
}
