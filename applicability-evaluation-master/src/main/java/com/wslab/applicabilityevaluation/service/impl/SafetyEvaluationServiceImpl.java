package com.wslab.applicabilityevaluation.service.impl;
import com.wslab.applicabilityevaluation.model.po.*;
import com.wslab.applicabilityevaluation.service.SafetyEvaluationService;
import org.springframework.stereotype.Service;
/**
 * 默认的安全性评估服务实现类，返回一个固定的安全性值。
 */
@Service
public class SafetyEvaluationServiceImpl implements SafetyEvaluationService {

    @Override
    public double calculateSafety(Powerunit powerUnit, GearboxNew gearboxNew, PropellerNew propellerNew,
                                  GrankShaft grankShaft, IntermediateShaft intermediateShaft, SternShaft sternShaft) {
        return 100.0;
    }
    @Override
    public double calculateSafety(Powerunit powerUnit) {
        return 100.0;
    }
}