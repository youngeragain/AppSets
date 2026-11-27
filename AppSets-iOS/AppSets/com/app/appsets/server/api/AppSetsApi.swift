//
//  AppSetsApi.swift
//  AppSets
//
//  Created by caiju Xu on 2024/7/8.
//

import Foundation

protocol AppSetsApi {
    
    func getAppToken() async -> DesignResponse<String>
    
    func getIndexApplications() async -> DesignResponse<[AppWithCategory]>
    
    func getSpotLight() async -> DesignResponse<SpotLight>
    
    func getIMBrokerProperties() async -> DesignResponse<String>
    
    func getUsersApplications(uid: String) async -> DesignResponse<[Application]>
    
    func createApplicationPreCheck(appName: String) async -> DesignResponse<Bool>
    
    func createApplication(params: [String: Any]) async -> DesignResponse<Bool>
    
    func getGenerateContent() async -> DesignResponse<String>
    
    func getMediaFallContents(page: Int, pageSize: Int) async -> DesignResponse<PagedContent<[MediaFallDataObject]>>
    
    func getMediaContent(type: String, page: Int, pageSize: Int) async -> DesignResponse<[MediaContent]>

    func getTencentCosSTS() async -> DesignResponse<TencentCosSTS>

    func getTencentCosRegionBucket() async -> DesignResponse<TencentCosRegionBucket>
}

