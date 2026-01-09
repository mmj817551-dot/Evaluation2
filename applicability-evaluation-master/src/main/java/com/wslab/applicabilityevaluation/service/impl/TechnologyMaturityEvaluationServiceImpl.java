package com.wslab.applicabilityevaluation.service.impl;
import com.wslab.applicabilityevaluation.model.po.*;
import com.wslab.applicabilityevaluation.service.TechnologyMaturityEvaluationService;
import org.springframework.stereotype.Service;
/**
 * 默认的技术成熟度评估服务实现类，返回一个固定的技术成熟度值。
 */
@Service
public class TechnologyMaturityEvaluationServiceImpl implements TechnologyMaturityEvaluationService {
    @Override
    public double calculateTechnologyMaturity(Powerunit powerUnit, GearboxNew gearboxNew, PropellerNew propellerNew,
                                            GrankShaft grankShaft, IntermediateShaft intermediateShaft, SternShaft sternShaft) {
        return 100.0;
    }
    @Override
    public double calculateTechnologyMaturity(Powerunit powerUnit) {
        return 100.0;
    }
}