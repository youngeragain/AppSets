//
//  AppConfig.swift
//  AppSets"
//
//  Created by caiju Xu on 2024/12/20.
//

import Foundation

class AppConfiguration{
    var canSignUp:Bool
    var apiSchema:String
    var apiHost:String
    var apiPort:Int
    var apiUrl:String
    var appSetsAppId:String
    var imBrokerProperties:String
    
    init(canSignUp: Bool, apiSchema: String, apiHost: String, apiPort: Int, apiUrl: String, appSetsAppId: String, imBrokerProperties: String) {
        self.canSignUp = canSignUp
        self.apiSchema = apiSchema
        self.apiHost = apiHost
        self.apiPort = apiPort
        self.apiUrl = apiUrl
        self.appSetsAppId = appSetsAppId
        self.imBrokerProperties = imBrokerProperties
    }
    
}

class AppConfig {
    
    private static let TAG = "AppConfig"
    
    public static let Instance: AppConfig = AppConfig()
    
    private var updateTime: Int = 0
    
    private var updating: Bool = false
    
    var appConfiguration: AppConfiguration

    private enum Keys {
        static let schema = "settings.server.schema"
        static let host = "settings.server.host"
        static let port = "settings.server.port"
    }

    private init(){
        let defaults = UserDefaults.standard
        appConfiguration = AppConfiguration(
            canSignUp: true,
            apiSchema: defaults.string(forKey: Keys.schema) ?? "https",
            apiHost: defaults.string(forKey: Keys.host) ?? "8.137.93.144",
            apiPort: defaults.object(forKey: Keys.port) as? Int ?? 3401,
            apiUrl: "",
            appSetsAppId: "APPSETS2023071579019880338529",
            imBrokerProperties: ""
        )
    }

    func updateServer(schema: String, host: String, port: Int) {
        PurpleLogger.current.d(AppConfig.TAG, "updateServer, schema:\(schema), host:\(host), port:\(port)")
        appConfiguration.apiSchema = schema
        appConfiguration.apiHost = host
        appConfiguration.apiPort = port
        appConfiguration.apiUrl = ""
        let defaults = UserDefaults.standard
        defaults.set(schema, forKey: Keys.schema)
        defaults.set(host, forKey: Keys.host)
        defaults.set(port, forKey: Keys.port)
    }
    
    
    func updateIMBrokerProperties(properties:String){
        PurpleLogger.current.d(AppConfig.TAG, "updateIMBrokerProperties")
        appConfiguration.imBrokerProperties = properties
    }
}
