package com.wslab.applicabilityevaluation.service.impl;
import com.wslab.applicabilityevaluation.mapper.ParameterMapper;
import com.wslab.applicabilityevaluation.model.po.*;
import com.wslab.applicabilityevaluation.service.FuelAvailabilityEvaluationService;
import com.wslab.applicabilityevaluation.util.CalculationUtils;
import org.springframework.stereotype.Service;
/**
 * 默认的燃料可供性评估服务实现类，返回一个固定的燃料可供性值。
 */
@Service
public class FuelAvailabilityEvaluationServiceImpl implements FuelAvailabilityEvaluationService {
    private final ParameterMapper parameterMapper;// 注入ParameterMapper，用于访问参数数据库

    public FuelAvailabilityEvaluationServiceImpl(ParameterMapper parameterMapper) {
        this.parameterMapper = parameterMapper;
    }

    @Override
    public double calculateFuelAvailability(Powerunit powerUnit, GearboxNew gearboxNew, PropellerNew propellerNew,
                                            GrankShaft grankShaft, IntermediateShaft intermediateShaft, SternShaft sternShaft)  {
        return 100.0;
    }
    @Override
    public double calculateFuelAvailability(Powerunit powerUnit) {
        // 参数校验
        if (powerUnit == null) {
            throw new IllegalArgumentException("动力单元不能为空");
        }
        // 获取船舶燃料载重吨位（假设为固定值或从参数中获取）
        double fuelTonnage = 1; // 假设燃料载重吨位为 1 吨

        // 计算每公里燃料消耗量
        CalculationUtils calculationUtils = new CalculationUtils();
        Parameters parameter = parameterMapper.findById(1L); // 从数据库获取参数
        double shipSpeed = calculationUtils.calculateShipSpeed(powerUnit, parameter);
        double fuelConsumptionPerKm = calculationUtils.calculateFuelConsumptionPerKm(
                powerUnit.getRatedPower(), powerUnit.getMinConsumption(), shipSpeed,parameter);
        // 计算续航能力（公里）
        double range = fuelTonnage / fuelConsumptionPerKm;
        // 评估燃料可供性（将续航能力映射到 0 到 100 的评分）
        return evaluateFuelAvailability(range);
    }
    /**
     * 评估燃料可供性（将续航能力映射到 0 到 100 的评分）
     *
     * @param range 续航能力（公里）
     * @return 燃料可供性评分（0 到 100）
     */
    private double evaluateFuelAvailability(double range) {
        // 定义续航能力的评分范围
        double minRange = 100; // 最小续航能力（公里）
        double maxRange = 1000; // 最大续航能力（公里）

        // 将续航能力映射到 0 到 100 的评分
        if (range <= minRange) {
            return 0; // 续航能力低于最小值，评分为 0
        } else if (range >= maxRange) {
            return 100; // 续航能力高于最大值，评分为 100
        } else {
            // 线性映射
            return (range - minRange) / (maxRange - minRange) * 100;
        }
    }
}