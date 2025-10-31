package com.omniguard.ai.riskdetector.repository;

import com.omniguard.ai.riskdetector.model.database.DetectionTypeCategoryGroup;
import com.omniguard.ai.riskdetector.model.database.OmniGuardResult;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ResultRepository extends MongoRepository<OmniGuardResult, String> {

    // 原有方法保持不变...

    /**
     * 按detectionType和category分组，统计对应的文档ID列表(旧版本，在result中)
     */
    @Aggregation(pipeline = {
            "{ $group: { _id: { detectionType: '$detectionType', category: '$result.category' }, ids: { $push: '$_id' } } }",
            "{ $project: { _id: 0, detectionType: '$_id.detectionType', category: '$_id.category', ids: 1 } }"
    })
    List<DetectionTypeCategoryGroup> findGroupedDetectionTypeCategories_old();

        /**
     * 按detectionType和category分组，统计对应的文档ID列表(新版本，在summary中)
     */
    @Aggregation(pipeline = {
        "{ $group: { _id: { detectionType: '$detectionType', category: '$summary.category' }, ids: { $push: '$_id' } } }",
        "{ $project: { _id: 0, detectionType: '$_id.detectionType', category: '$_id.category', ids: 1 } }"
})
List<DetectionTypeCategoryGroup> findGroupedDetectionTypeCategories();
}