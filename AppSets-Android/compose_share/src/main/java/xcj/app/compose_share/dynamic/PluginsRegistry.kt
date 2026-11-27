package xcj.app.compose_share.dynamic

import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.gson.Gson
import dalvik.system.DexClassLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import xcj.app.compose_share.purple_module.ModuleConstant
import xcj.app.starter.android.datastore.PreferencesStore
import xcj.app.starter.android.datastore.preferencesStore
import xcj.app.starter.android.util.PurpleLogger
import xcj.app.starter.test.DexClassScanner
import xcj.app.starter.test.LocalAndroidContextFileDir
import java.io.File

object PluginsRegistry : IPluginsRegistry {

    private const val TAG = "PluginsRegistry"

    private const val KEY_DYNAMIC_COMPOSE_KEYS = "dynamic_compose_keys"
    private const val PREFIX_DYNAMIC_COMPOSE = "dynamic_compose_"

    private val store: PreferencesStore by lazy {
        preferencesStore(ModuleConstant.MODULE_SHARED_PREFERENCES_DEFAULT)
    }

    private fun composeKey(key: String) = stringPreferencesKey(PREFIX_DYNAMIC_COMPOSE + key)
    private val dynamicComposeKeysKey = stringPreferencesKey(KEY_DYNAMIC_COMPOSE_KEYS)

    private suspend fun readString(key: String): String? {
        return store.get(stringPreferencesKey(key), "").ifEmpty { null }
    }

    suspend fun loadMethodsToContainer(composeMethodsAware: ComposeMethodsAware) {
        withContext(
            Dispatchers.IO +
                    CoroutineExceptionHandler { _, throwable ->
                        throwable.printStackTrace()
                        PurpleLogger.current.d(
                            TAG,
                            "exception occur from coroutineScope, throwable:${throwable.message}"
                        )
                    }
        ) {
            PurpleLogger.current.d(TAG, "loadMethodsToContainer")
            val methodsContainer: MutableList<ComposeMethodsWrapper> =
                mutableListOf()

            val loadAllAAR = loadAllAAR<IComposeMethodsAware>()
            if (loadAllAAR.isNullOrEmpty()) {
                composeMethodsAware.setMethodsContainer(methodsContainer)
                return@withContext
            }
            val defaultComposeDynamicLoader = DefaultComposeDynamicLoader(composeMethodsAware)
            loadAllAAR.forEach { (aarName, clazzList) ->
                clazzList?.forEach { iComposeMethod ->
                    defaultComposeDynamicLoader.loadByClass(
                        methodsContainer,
                        aarName,
                        iComposeMethod
                    )
                }
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <I : IComposeMethodsAware> loadAllAAR(): Map<String, List<Class<I>>?>? {
        val preferences = store.preferences.first()
        val keysJson = preferences[dynamicComposeKeysKey]
        if (keysJson.isNullOrEmpty()) {
            return null
        }
        val aarClazzListMap = mutableMapOf<String, List<Class<I>>>()
        val gson = Gson()
        val dynamicComposeKeys = gson.fromJson(keysJson, DynamicComposeKeys::class.java)
        dynamicComposeKeys.keys.mapNotNull { key ->
            val value = preferences[composeKey(key)]
            if (value.isNullOrEmpty()) {
                return@mapNotNull null
            } else {
                value
            }
        }.forEach {
            val dynamicComposeKeyObject = gson.fromJson(it, DynamicComposeKeyObject::class.java)
            if (!dynamicComposeKeyObject.aarPath.isNullOrEmpty()) {
                val file = File(dynamicComposeKeyObject.aarPath!!)
                if (file.exists()) {
                    val clazzList = mutableListOf<Class<I>>()

                    val dexClassLoader = DexClassLoader(
                        dynamicComposeKeyObject.aarPath,
                        LocalAndroidContextFileDir.current.dynamicAAROPTDir,
                        null,
                        javaClass.classLoader
                    )
                    dynamicComposeKeyObject.classNameList?.forEach { iComposeMethodClassName ->
                        runCatching {
                            clazzList.add(dexClassLoader.loadClass(iComposeMethodClassName) as Class<I>)
                        }.onFailure {
                            PurpleLogger.current.d(TAG, "loadAllAAR, exception:${it.message}")
                        }
                    }
                    if (clazzList.isNotEmpty()) {
                        aarClazzListMap[file.nameWithoutExtension] = clazzList
                    }
                }
            }
        }
        return aarClazzListMap
    }

    suspend fun registerAARFromExternal(filePath: String): Boolean {
        val file = File(filePath)
        PurpleLogger.current.d(
            TAG,
            "registerAARFromExternal, file.exist:${file.exists()}"
        )
        if (!file.exists()) {
            return false
        }
        val dynamicAARDir = LocalAndroidContextFileDir.current.dynamicAARDir
        if (dynamicAARDir.isNullOrEmpty()) {
            return false
        }
        val dir = File(dynamicAARDir)
        if (!dir.exists() || !dir.isDirectory) {
            return false
        }
        return try {
            val result = registerByAAR(file.path)
            if (result) {
                PurpleLogger.current.d(TAG, "loadAARFromExternal success!")
            } else {
                PurpleLogger.current.d(TAG, "loadAARFromExternal failed!")
            }
            result
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (exception: Exception) {
            exception.printStackTrace()
            PurpleLogger.current.d(
                TAG,
                "loadAARFromExternal failed! exception " + exception.message
            )
            false
        }
    }

    override suspend fun registerByAAR(aarPath: String): Boolean = withContext(Dispatchers.IO) {
        val file = File(aarPath)
        if (!file.exists()) {
            PurpleLogger.current.d(
                TAG,
                "registerByAAR, early return because the aar file not exist!"
            )
            return@withContext false
        }
        val key = file.nameWithoutExtension
        val keyObjectJson = readString(PREFIX_DYNAMIC_COMPOSE + key)
        if (!keyObjectJson.isNullOrEmpty()) {
            PurpleLogger.current.d(
                TAG,
                "registerByAAR, early return because this has same aar file!"
            )
            return@withContext false
        }
        val iComposeMethodsClazzList = try {
            val dexClassLoader =
                DexClassLoader(
                    aarPath,
                    LocalAndroidContextFileDir.current.dynamicAAROPTDir,
                    null,
                    javaClass.classLoader
                )
            DexClassScanner.setDexClassLoader(dexClassLoader)
            try {
                DexClassScanner.getAllClassByInterface(
                    IComposeMethodsAware::class.java,
                    "xcj.app.compose_share"
                )?.filterNot {
                    it == AbstractComposeMethodsAware::class.java
                }
            } finally {
                DexClassScanner.setDexClassLoader(null)
            }
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (exception: Exception) {
            exception.printStackTrace()
            PurpleLogger.current.d(
                TAG,
                "Load IComposeMethod failed!" + exception.message
            )
            return@withContext false
        }
        if (iComposeMethodsClazzList.isNullOrEmpty()) {
            PurpleLogger.current.d(
                TAG,
                "registerByAAR, early return because iComposeMethodsClazzList isNullOrEmpty!"
            )
            return@withContext false
        }
        PurpleLogger.current.d(
            TAG,
            "Load IComposeMethod success! size of methods:${iComposeMethodsClazzList.size}"
        )
        try {
            val gson = Gson()
            store.edit { preferences ->
                val dynamicComposeKeyObject = DynamicComposeKeyObject(
                    aarPath,
                    iComposeMethodsClazzList.mapNotNull { clazz -> clazz.canonicalName }
                        .toMutableList()
                )
                preferences[composeKey(key)] = gson.toJson(dynamicComposeKeyObject)

                val keysJson = preferences[dynamicComposeKeysKey]
                val dynamicComposeKeys = if (keysJson.isNullOrEmpty()) {
                    DynamicComposeKeys(mutableListOf())
                } else {
                    gson.fromJson(keysJson, DynamicComposeKeys::class.java)
                        ?: DynamicComposeKeys(mutableListOf())
                }
                if (!dynamicComposeKeys.keys.contains(key)) {
                    dynamicComposeKeys.keys.add(key)
                }
                preferences[dynamicComposeKeysKey] = gson.toJson(dynamicComposeKeys)
            }
            true
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (exception: Exception) {
            exception.printStackTrace()
            PurpleLogger.current.d(TAG, "registerByAAR, save failed:${exception.message}")
            false
        }
    }

    suspend fun unRegisterByAARByUser(
        aarName: String,
        iComposeMethods: IComposeMethodsAware? = null,
        onFinish: (() -> Unit)? = null,
    ) {
        try {
            var aarPathToDelete: String? = null
            store.edit { preferences ->
                val keyObjectJson = preferences[composeKey(aarName)] ?: return@edit
                val gson = Gson()
                val dynamicComposeKeyObject =
                    gson.fromJson(keyObjectJson, DynamicComposeKeyObject::class.java)
                        ?: return@edit
                val shouldRemoveKey = if (iComposeMethods == null) {
                    true
                } else {
                    dynamicComposeKeyObject.classNameList?.removeIf {
                        it == iComposeMethods::class.java.canonicalName
                    }
                    dynamicComposeKeyObject.classNameList.isNullOrEmpty()
                }
                if (shouldRemoveKey) {
                    aarPathToDelete = dynamicComposeKeyObject.aarPath
                    preferences.remove(composeKey(aarName))
                    val keysJson = preferences[dynamicComposeKeysKey]
                    if (!keysJson.isNullOrEmpty()) {
                        val dynamicComposeKeys =
                            gson.fromJson(keysJson, DynamicComposeKeys::class.java)
                        if (dynamicComposeKeys != null) {
                            dynamicComposeKeys.keys.removeIf { it == aarName }
                            if (dynamicComposeKeys.keys.isEmpty()) {
                                preferences.remove(dynamicComposeKeysKey)
                            } else {
                                preferences[dynamicComposeKeysKey] =
                                    gson.toJson(dynamicComposeKeys)
                            }
                        }
                    }
                } else {
                    preferences[composeKey(aarName)] = gson.toJson(dynamicComposeKeyObject)
                }
            }
            aarPathToDelete?.let { path ->
                val aarFile = File(path)
                if (aarFile.exists()) {
                    aarFile.delete()
                }
            }
            PurpleLogger.current.d(
                TAG,
                "unRegisterByAARByUser success: iComposeMethods:${iComposeMethods}"
            )
            onFinish?.invoke()
        } catch (cancellationException: CancellationException) {
            throw cancellationException
        } catch (exception: Exception) {
            PurpleLogger.current.d(
                TAG,
                "unRegisterByAARByUser failed:${exception.message}"
            )
        }
    }

    override fun unRegisterByAAR(aarPath: String): Boolean {
        return false
    }

    override fun registerByClassName(key: String, vararg className: String) {

    }

    override fun <I : IComposeMethodsAware> registerByClass(key: String, vararg clazz: Class<I>) {

    }
}
