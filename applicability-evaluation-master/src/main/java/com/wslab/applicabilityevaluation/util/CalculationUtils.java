package com.wslab.applicabilityevaluation.util;
import com.wslab.applicabilityevaluation.model.po.Parameters;
import com.wslab.applicabilityevaluation.model.po.Powerunit;

public class CalculationUtils {
    /**
     * 计算船速
     *
     * @param powerUnit 动力单元
     * @param parameter 参数对象
     * @return 船速
     */
    public double calculateShipSpeed(Powerunit powerUnit, Parameters parameter) {
        double baseSpeed = 0.85 * Math.pow(powerUnit.getRatedPower() / parameter.getDeadWeightTonnage(), 0.333) * 36;
        // 根据水域类型应用风浪修正（沿海修正更强）
        double waveFactor = parameter.getWaterArea().equals("沿海") ?
                0.90 :  // 沿海默认降速10%
                0.98;   // 内河默认降速2%
        return baseSpeed * waveFactor;
    }

    public double calculateWaveFuelPenalty(String waterArea) {
        // 基于水域类型的经验系数
        return waterArea.equals("沿海") ? 1.18 : 1.0; // 内河不变
    }
    /**
     * 计算每公里燃料消耗量(吨)
     *
     * @param ratedPower 额定功率
     * @param minConsumption 最低消耗
     * @param shipSpeed 船速
     * @return 每公里燃料消耗量
     */
    public double calculateFuelConsumptionPerKm(double ratedPower, double minConsumption, double shipSpeed,Parameters parameter) {
        double baseConsumption = (ratedPower * minConsumption) * 0.000001 / shipSpeed;
        // 计算每公里燃料消耗量 (每公里燃料消耗量 = 额定功率 * 最低消耗 / 船速)
        return baseConsumption * calculateWaveFuelPenalty(parameter.getWaterArea());
    }

    /**
     * 航段不同燃料可供情况下最少运行距离
     * @param powerUnitType 动力类别
     * @return
     */
    public double getMaxDistance(String powerUnitType){
        return switch (powerUnitType) {
            case "LNG内燃机动力系统", "LNG燃料电池系统", "LNG-电动混合动力系统", "柴油-LNG-电动混合动力系统" -> 400;
            case "磷酸铁锂动力电池系统", "三元锂动力电池系统", "锰酸锂动力电池系统", "钛酸锂动力电池系统" -> 220;
            case "氢内燃机动力系统", "氢燃料电池系统", "燃料电池-电动混合动力系统" -> 358;
            case "生物柴油内燃机动力系统", "柴油-电动混合动力系统", "" -> 220;
            case "生物甲醇内燃机动力系统", "甲醇燃料电池系统" -> 360;
            case "氨内燃机动力系统", "氨燃料电池系统" -> 358;
            default -> throw new IllegalArgumentException("未知的动力类别: " + powerUnitType);
        };
    }

    /**
     * 计算载货量
     *
     * @param powerUnit 动力单元
     * @param parameter 参数对象
     * @return 载货量（吨）
     */
    public double calculateCargoTonnage(Powerunit powerUnit, Parameters parameter) {
        double dwt = parameter.getDeadWeightTonnage(); // 获取船舶的载重吨位（DWT）
        double shipSpeed = calculateShipSpeed(powerUnit, parameter); // 计算船舶航速
        double fuelConsumptionPerKm = calculateFuelConsumptionPerKm(
                powerUnit.getRatedPower(), powerUnit.getMinConsumption(), shipSpeed,parameter); // 计算每公里燃料消耗量
        double adjustedConsumption = fuelConsumptionPerKm *
                calculateWaveFuelPenalty(parameter.getWaterArea());
        double maxDistance = getMaxDistance(powerUnit.getPowerType()); // 获取最大航行距离
        double fuelTonnage = adjustedConsumption * maxDistance * 1.8; // 计算燃料载重
        return (dwt - fuelTonnage)* 0.8; // 返回载货量
    }


}
