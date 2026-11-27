package xcj.app.starter.test

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import xcj.app.starter.android.util.PurpleLogger

class DefinitionsCollector {

    companion object {
        private const val TAG = "DefinitionsCollector"
        private const val DEFINITION_ROOT_FOLDER_NAME = "purple_info"
        private val gson = Gson()
    }

    fun collectDefinitions(
        purpleContext: PurpleContext,
        definitionJsonFileName: String = "definition.json"
    ) {
        PurpleLogger.current.d(
            TAG,
            "collectDefinitions, purpleContext:$purpleContext"
        )
        if (purpleContext is SimplePurpleForAndroidContext) {
            doAndroidCollectMethod(purpleContext, definitionJsonFileName)
        } else {
            doAnotherPlatformCollectMethod()
        }
    }

    private fun doAndroidCollectMethod(
        purpleContext: SimplePurpleForAndroidContext,
        definitionJsonFileName: String
    ) {
        PurpleLogger.current.d(TAG, "doAndroidCollectMethod")
        val assetManager = LocalApplication.current.assets
        val modulesDefinition = assetManager.list(DEFINITION_ROOT_FOLDER_NAME)
        if (modulesDefinition.isNullOrEmpty()) {
            return
        }

        val mergedDefinitions = linkedMapOf<String, MutableSet<String>>()
        modulesDefinition.forEach { folderName ->
            runCatching {
                assetManager.open(
                    "$DEFINITION_ROOT_FOLDER_NAME/$folderName/$definitionJsonFileName"
                ).bufferedReader().use { reader ->
                    val definitionRawText = reader.readText()
                    if (definitionRawText.isEmpty()) {
                        PurpleLogger.current.d(
                            TAG,
                            "definitionRawText is empty for module:$folderName"
                        )
                        return@use
                    }
                    val purpleJsonDefinitions = gson.fromJson<Map<String, List<String>>>(
                        definitionRawText,
                        object : TypeToken<Map<String, List<String>>>() {}.type
                    )
                    purpleJsonDefinitions?.forEach { (definitionKey, classNames) ->
                        mergedDefinitions
                            .getOrPut(definitionKey) { linkedSetOf() }
                            .addAll(classNames)
                    }
                }
            }.onFailure { throwable ->
                PurpleLogger.current.e(
                    TAG,
                    "doAndroidCollectMethod failed for module:$folderName",
                    throwable
                )
            }
        }
        PurpleLogger.current.d(
            TAG,
            "doAndroidCollectMethod, definitionGroups:${mergedDefinitions.size}"
        )
        populateDefinitions(
            purpleContext,
            mergedDefinitions.mapValues { (_, value) -> value.toList() }
        )
    }

    private fun populateDefinitions(
        purpleContext: PurpleContext,
        definitions: Map<String, List<String>>,
    ) {
        definitions.forEach { (definitionKey, classNames) ->
            if (Anything::class.java.canonicalName == definitionKey) {
                purpleContext.definitionAnythingComponents.addAll(classNames)
                return@forEach
            }
            runCatching {
                val designDefinitionKClass = Class.forName(definitionKey)
                val userCustomKClassSet = classNames.mapNotNull { className ->
                    runCatching {
                        Class.forName(className)
                    }.onFailure { throwable ->
                        PurpleLogger.current.e(
                            TAG,
                            "definition class not found:$className",
                            throwable
                        )
                    }.getOrNull()
                }
                purpleContext.definitionClassMap[designDefinitionKClass] =
                    mutableSetOf<Class<*>>().apply {
                        purpleContext.definitionClassMap[designDefinitionKClass]?.let {
                            addAll(it)
                        }
                        addAll(userCustomKClassSet)
                    }
            }.onFailure { throwable ->
                PurpleLogger.current.e(
                    TAG,
                    "populateDefinitions failed for:$definitionKey",
                    throwable
                )
            }
        }
    }

    private fun doAnotherPlatformCollectMethod() {
        PurpleLogger.current.d(TAG, "doAnotherPlatformCollectMethod")
    }
}
