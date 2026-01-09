package com.wslab.applicabilityevaluation.service;
import com.wslab.applicabilityevaluation.model.po.*;
/**
 * 经济性评估服务接口，定义经济性指标的计算方法。
 */
public interface EconomicEvaluationService {
    /**
     * 计算经济性指标，基于不同的设备组合。
     * @param powerUnit 动力单元
     * @param gearboxNew 新齿轮箱
     * @param propellerNew 新螺旋桨
     * @param grankShaft 曲轴
     * @param intermediateShaft 中间轴
     * @param sternShaft 尾轴
     * @return 计算后的经济性值
     */
    double calculateEconomic(Powerunit powerUnit, GearboxNew gearboxNew, PropellerNew propellerNew,
                             GrankShaft grankShaft, IntermediateShaft intermediateShaft, SternShaft sternShaft);

    /**
     * 计算经济性指标，基于动力单元。
     * @param powerUnit 动力单元
     * @return 计算后的经济性值
     */
    double calculateEconomic(Powerunit powerUnit);
}
