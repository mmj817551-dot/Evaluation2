package com.wslab.applicabilityevaluation.service.impl;

import com.wslab.applicabilityevaluation.mapper.InlandRiverSegmentMapper;
import com.wslab.applicabilityevaluation.mapper.ParameterMapper;
import com.wslab.applicabilityevaluation.mapper.FuelMapper;
import com.wslab.applicabilityevaluation.model.po.*;
import com.wslab.applicabilityevaluation.service.EconomicEvaluationService;
import com.wslab.applicabilityevaluation.util.CalculationUtils;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 经济性评估服务实现类，负责根据设备组合计算经济性指标。
 */
@Service
public class EconomicEvaluationServiceImpl implements EconomicEvaluationService {
    private static final Logger logger = LoggerFactory.getLogger(EvaluationServiceImpl.class);
    // 常量定义：用于存储一些不变的静态数据，如平均价格和集装箱重量
    private static final double AVG_CONTAINER_PRICE = 2173; // 年平均集装箱价格
    private static final double AVG_BULK_PRICE = 1825; // 年平均散货价格
    private static final double AVG_LIQUID_CARGO_PRICE = 4409.56; // 年平均液货价格
    private static final double AVG_TICKET_PRICE = 4876.4; // 年平均客票价格
    private static final double BOX_WEIGHT = 30.5; // 每个集装箱的重量

    private final ParameterMapper parameterMapper;// 注入ParameterMapper，用于访问参数数据库

    private final FuelMapper fuelMapper;  // 注入FuelMapper，用于访问燃料数据库

    private final InlandRiverSegmentMapper inlandRiverSegmentMapper; // 注入InlandRiverSegmentMapper，用于访问内河水域表

    public EconomicEvaluationServiceImpl(FuelMapper fuelMapper, ParameterMapper parameterMapper, InlandRiverSegmentMapper inlandRiverSegmentMapper) {
        this.fuelMapper = fuelMapper;
        this.parameterMapper = parameterMapper;
        this.inlandRiverSegmentMapper = inlandRiverSegmentMapper;
    }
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
    @Override
    public double calculateEconomic(Powerunit powerUnit, GearboxNew gearboxNew, PropellerNew propellerNew,
                                    GrankShaft grankShaft, IntermediateShaft intermediateShaft, SternShaft sternShaft) {
        // 获取Parameter对象
        Parameters parameter = parameterMapper.findById(1L);  // 假设我们从数据库获取第一个Parameter记录
        String shipType = parameter.getShipType();  // 从Parameter对象中获取船型
        // 1. 计算预估总收入，根据不同的船型调用相应的计算方法
        double estimatedTotalIncome = 1000000 * calculateEstimatedTotalIncome(shipType, powerUnit, parameter);
        // 2. 计算船舶报废收益
        double retirementAllowance = calculateRetirementAllowance(powerUnit, parameter);
        // 计算船舶报废收益，考虑动力单元的折扣率，主辅机计算两次
        double shipScrappingRevenue = (2 * powerUnit.getPrice() * powerUnit.getDiscountRate()) +
                retirementAllowance;
        // 3. 计算动力消耗总成本
        // 计算船速 (V)
        CalculationUtils calculationUtils = new CalculationUtils();
        double shipSpeed = calculationUtils.calculateShipSpeed(powerUnit, parameter);
        // 计算总行驶里程数
        double totalMileage = shipSpeed * powerUnit.getServiceLife() * 365 * 24;
        // 计算每公里燃料消耗量
        double fuelConsumptionPerKm = calculationUtils.calculateFuelConsumptionPerKm(powerUnit.getRatedPower(), powerUnit.getMinConsumption(), shipSpeed,parameter);
        // 从数据库中获取对应燃料的数据
        String fuelType = powerUnit.getFuelType();
        // 查找对应的燃料价格
        double fuelPrice = fuelMapper.findFuelByType(fuelType);
        // 计算燃料附加成本
        // 初始化燃料附加成本
        double fuelAdditionalCost = switch (fuelType) {
            case "高硫油" -> calculateScrubberCost(parameter); // 高硫油需考虑洗涤塔成本
            case "绿色甲醇" -> -calculateGreenMethanolSubsidy(fuelConsumptionPerKm, fuelPrice); // 环保补贴
            case "灰色甲醇" -> calculateCarbonEmissionCost(powerUnit, fuelConsumptionPerKm); // 碳排放成本
            case "低硫油" -> 0.0; // 无需额外成本
            default -> 0.0; // 其他燃料无附加成本
        };
        // 计算动力消耗总成本
        double totalFuelCost = totalMileage * fuelConsumptionPerKm * fuelPrice + fuelAdditionalCost;
        //double totalFuelCost = totalMileage * fuelConsumptionPerKm * fuelPrice ;
        // 4. 计算初始投资成本
        double initialInvestmentCost =  powerUnit.getPrice() +
                propellerNew.getPrice() + gearboxNew.getPrice() + grankShaft.getPrice() + intermediateShaft.getPrice() +sternShaft.getPrice();
        // 5. 计算运行维护成本
        double maintenanceCost =  calculateMaintenanceCost(powerUnit);
        // 返回计算的经济性指标值
        return estimatedTotalIncome + shipScrappingRevenue - totalFuelCost - initialInvestmentCost - maintenanceCost;
    }

    /**
     * 计算经济性指标，基于动力单元。
     * @param powerUnit 动力单元
     * @return 计算后的经济性值
     */
    @Override
    public double calculateEconomic(Powerunit powerUnit) {
        // 获取Parameter对象
        Parameters parameter = parameterMapper.findById(1L);  // 假设我们从数据库获取第一个Parameter记录
        String shipType = parameter.getShipType();  // 从Parameter对象中获取船型
        String waterArea = parameter.getWaterArea(); // waterArea="沿海"或"内河"

        // 1. 计算预估总收入，根据不同的船型调用相应的计算方法
        double estimatedTotalIncome = 10000 * calculateEstimatedTotalIncome(shipType, powerUnit, parameter);

        // 2. 计算船舶报废收益
        double retirementAllowance = calculateRetirementAllowance(powerUnit, parameter);
        // 计算船舶报废收益，考虑动力单元的折扣率，主辅机计算两次
        double shipScrappingRevenue = (2 * powerUnit.getPrice() * powerUnit.getDiscountRate()) + retirementAllowance;

        // 3. 计算动力消耗总成本
        // 计算船速 (V)
        CalculationUtils calculationUtils = new CalculationUtils();
        double shipSpeed = calculationUtils.calculateShipSpeed(powerUnit, parameter);
        int segmentLength  = inlandRiverSegmentMapper.selectSegmentLengthBySegment(parameter.getSegment()); //获取航段长度
        String segmentName = parameter.getSegment(); // 例如 "大连-天津"
        List<String> ports = parsePortsFromSegment(segmentName);
        double sailingTime = segmentLength /shipSpeed; //每次运输的航行时间
        // 计算年运输次数，动态运营参数
        int operatingDaysPerYear = waterArea.equals("沿海") ? 300 : 350;
        int loadingUnloadingTime = waterArea.equals("沿海") ? 10 * 24 : 8 * 24;
        int transportTimes = (int) ((operatingDaysPerYear * 24) / (sailingTime + loadingUnloadingTime));
        // 计算总行驶里程数
        double totalMileage = transportTimes * powerUnit.getServiceLife() * segmentLength;
        // 计算每公里燃料消耗量
        double fuelConsumptionPerKm = calculationUtils.calculateFuelConsumptionPerKm(powerUnit.getRatedPower(), powerUnit.getMinConsumption(), shipSpeed,parameter);
        // 从数据库中获取对应燃料的数据
        String fuelType = powerUnit.getFuelType();
        // 查找对应的燃料价格
        double fuelPrice = fuelMapper.findFuelByType(fuelType);
        // 计算燃料附加成本
        double fuelAdditionalCost = switch (fuelType) {
            case "高硫油" -> parameter.getWaterArea().equals("沿海") ?
                    0.0 : calculateScrubberCost(parameter); // 环渤海禁用高硫油
            case "绿色甲醇" -> -calculateGreenMethanolSubsidy(fuelConsumptionPerKm, fuelPrice); // 环保补贴
            case "灰色甲醇" -> calculateCarbonEmissionCost(powerUnit, fuelConsumptionPerKm); // 碳排放成本
            case "低硫油" -> 0.0; // 无需额外成本
            case "LNG" -> parameter.getWaterArea().equals("沿海") ? -calculateLNGSubsidy(ports,powerUnit) : 0.0;
            default -> 0.0; // 其他燃料无附加成本
        };
        // 计算动力消耗总成本
        double totalFuelCost = totalMileage * fuelConsumptionPerKm * fuelPrice + fuelAdditionalCost;

        // 4. 计算初始投资成本（仅考虑动力单元）
        double initialInvestmentCost = powerUnit.getPrice();

        // 5. 计算运行维护成本
        double maintenanceCost = calculateMaintenanceCostAddPoint(powerUnit,parameter);

        // 返回计算的经济性指标值
        return estimatedTotalIncome + shipScrappingRevenue - totalFuelCost - initialInvestmentCost - maintenanceCost;
    }
    /**
     * 根据船型计算预估总收入
     *
     * @param shipType 船型
     * @param powerUnit 动力单元
     * @param parameter 参数对象
     * @return 预估总收入
     */
    private double calculateEstimatedTotalIncome(String shipType, Powerunit powerUnit, Parameters parameter) {
        return switch (shipType.toLowerCase()) {
            case "集装箱船" -> calculateContainerShipIncome(powerUnit, parameter);
            case "散货船" -> calculateBulkCarrierIncome(powerUnit, parameter);
            case "液货船" -> calculateTankerIncome(powerUnit, parameter);
            case "客船" -> calculatePassengerShipIncome(powerUnit);
            default -> throw new IllegalArgumentException("未知的船型: " + shipType);
        };
    }

    /**
     * 计算集装箱船的预估收入
     *
     * @param powerUnit 动力单元
     * @param parameter 参数对象
     * @return 预估总收入
     */
    private double calculateContainerShipIncome(Powerunit powerUnit, Parameters parameter) {
        double serviceLife = powerUnit.getServiceLife();  // 获取使用年限
        double boxCount = parameter.getDeadWeightTonnage() / BOX_WEIGHT;  // 计算箱数
        double transportTimes = 1536667 / parameter.getDeadWeightTonnage();  // 计算运输次数
        // 预估总收入 = 使用年限 * 年运输收入（年平均集装箱价格 * 箱数 * 运输次数）
        return serviceLife * (AVG_CONTAINER_PRICE * boxCount * transportTimes);  // 计算总收入
    }

    /**
     * 计算散货船的预估收入(煤炭)
     *
     * @param powerUnit 动力单元
     * @param parameter 参数对象
     * @return 预估总收入
     */
    private double calculateBulkCarrierIncome(Powerunit powerUnit, Parameters parameter) {
        double serviceLife = powerUnit.getServiceLife();  // 获取使用年限
        //1.计算年运输次数 = 每年运营天数/每次运输的总时间
        int segmentLengthBySegment = inlandRiverSegmentMapper.selectSegmentLengthBySegment(parameter.getSegment()); //获取航段长度
        CalculationUtils calculationUtils = new CalculationUtils();
        double shipSpeed = calculationUtils.calculateShipSpeed(powerUnit, parameter); //计算船舶的航速
        double sailingTime = segmentLengthBySegment/shipSpeed; //每次运输的航行时间(h)
        // 计算年运输次数
        int operatingDaysPerYear = 350; // 每年运营天数
        int loadingUnloadingTime = 6 * 10; // 每次装卸货时间（小时）
        int transportTimes = (int) ((operatingDaysPerYear * 24) / (sailingTime + loadingUnloadingTime));
        //2.计算货物吨数，该参数与船舶燃料可供性有关
        double cargoTonnage = calculationUtils.calculateCargoTonnage(powerUnit, parameter);
        // 预估总收入 = 使用年限 * 年运输收入（年平均散货价格 * 货物吨数 * 运输次数）
        return serviceLife * (AVG_BULK_PRICE * cargoTonnage * transportTimes);  // 计算总收入
    }

    /**
     * 计算液货船的预估收入(石油)
     *
     * @param powerUnit 动力单元
     * @param parameter 参数对象
     * @return 预估总收入
     */
    private double calculateTankerIncome(Powerunit powerUnit, Parameters parameter) {
        double serviceLife = powerUnit.getServiceLife();  // 获取使用年限
        double cargoTonnage = parameter.getDeadWeightTonnage();  // 获取货物吨数
        long annualTraffic = 3000000000L;  // 年运输量
        double transportTimes = annualTraffic / parameter.getDeadWeightTonnage();  // 计算运输次数
        return serviceLife * (AVG_LIQUID_CARGO_PRICE * cargoTonnage * transportTimes);  // 计算总收入
    }

    /**
     * 计算客船的预估收入
     *
     * @param powerUnit 动力单元
     * @return 预估总收入
     */
    private double calculatePassengerShipIncome(Powerunit powerUnit) {
        // 使用与客船相关的参数计算收入
        //邮轮30%、渡轮40%、夜航船20%、高速船10%
        double serviceLife = powerUnit.getServiceLife();  // 获取使用年限
        double passengerCount = 1500;  // 假设乘客数量，船型吨位和乘客数量相关
        double transportTimes = 7500000 / passengerCount;  // 计算运输次数
        // 预估总收入 = 使用年限 * 年运输收入（年平均票价 * 乘客数量 * 运输次数）
        return serviceLife * (AVG_TICKET_PRICE * passengerCount * transportTimes);  // 计算总收入
    }

    /**
     * 计算船舶报废收益
     *
     * @param powerUnit 动力单元
     * @param parameter 参数对象
     * @return 报废收益
     */
    private double calculateRetirementAllowance(Powerunit powerUnit, Parameters parameter) {
        String shipType = parameter.getShipType();  // 获取船型（散货船、集装箱船、客船等）
        String operationArea = parameter.getWaterArea();  // 获取操作区域（内河、沿海）
        double shipAge = powerUnit.getServiceLife();  // 获取船龄
        double grossTonnage = parameter.getShipTonnage();  // 获取总吨位

        // 新增沿海破损加速系数（建议值1.15-1.25）
        double coastalDamageFactor = operationArea.equals("沿海") ? 1.2 : 1.0;

        // 1. 获取补贴标准
        double subsidyStandard = getSubsidyStandard(parameter, operationArea);
        // 2. 获取船舶类型系数
        double shipTypeCoefficient = getShipTypeCoefficient(shipType);
        // 3. 获取船龄系数
        double shipAgeCoefficient = getShipAgeCoefficient(shipAge, operationArea, shipType);
        // 4. 计算补贴收益
        return subsidyStandard * shipTypeCoefficient * (shipAgeCoefficient / coastalDamageFactor)  * grossTonnage;
    }

    /**
     * 根据操作区域获取补贴标准
     *
     * @param parameter 参数对象
     * @param operationArea 操作区域
     * @return 补贴标准
     */
    private double getSubsidyStandard(Parameters parameter, String operationArea) {
        if (!operationArea.equalsIgnoreCase("内河") && !operationArea.equalsIgnoreCase("沿海")) {
            throw new IllegalArgumentException("未知的航行水域: " + operationArea);
        }
        double base = 1000 * parameter.getShipTonnage();
        double areaFactor = operationArea.equalsIgnoreCase("沿海") ? 1.2 : 1.0;
        double typeFactor = switch(parameter.getShipType().toLowerCase()) {
            case "客船", "液货船" -> 1.3;
            case "集装箱船" -> 1.1;
            default -> 1.0;
        };
        return base * areaFactor * typeFactor;
    }

    /**
     * 根据船型获取船型系数
     *
     * @param shipType 船型
     * @return 船型系数
     */
    private double getShipTypeCoefficient(String shipType) {
        // 根据船型返回船型系数
        return switch (shipType.toLowerCase()) {
            case "散货船", "矿砂船", "散装水泥船", "杂货船", "其他货船" -> 1.0;
            case "集装箱船", "冷藏船", "多用途船", "货滚船", "木材船" -> 1.2;
            case "客船", "客滚船", "客渡船", "客货渡", "液货船" -> 1.5;
            default -> throw new IllegalArgumentException("未知的船型: " + shipType);
        };
    }

    /**
     * 根据船龄和操作区域获取船龄系数
     *
     * @param shipAge 船龄
     * @param operationArea 操作区域
     * @param shipType 船型
     * @return 船龄系数
     */
    private double getShipAgeCoefficient(double shipAge, String operationArea, String shipType) {
        if (operationArea.equalsIgnoreCase("内河")) {
            return calculateShipAgeCoefficientForInland(shipAge, shipType);
        } else if (operationArea.equalsIgnoreCase("沿海")) {
            return calculateShipAgeCoefficientForCoastal(shipAge, shipType);
        } else {
            throw new IllegalArgumentException("未知的航行水域: " + operationArea);
        }
    }

    /**
     * 计算内河船龄系数
     *
     * @param shipAge 船龄
     * @param shipType 船型
     * @return 船龄系数
     */
    private double calculateShipAgeCoefficientForInland(double shipAge, String shipType) {
        if (shipType.equalsIgnoreCase("客船")) {
            if (shipAge > 10 && shipAge <= 15) return 1.0;
            if (shipAge > 15 && shipAge <= 20) return 0.7;
            if (shipAge > 20 && shipAge <= 25) return 0.5;
            throw new IllegalArgumentException("内河客船船龄超出范围: " + shipAge + "，内河客船船龄范围为10-25年");
        } else {
            if (shipAge > 10 && shipAge <= 20) return 1.0;
            if (shipAge > 20 && shipAge <= 25) return 0.7;
            if (shipAge > 25 && shipAge <= 30) return 0.5;
            throw new IllegalArgumentException("内河其他类型船船龄超出范围: " + shipAge + "，内河其他类型船船龄范围为10-30年");
        }
    }

    /**
     * 计算沿海船龄系数
     *
     * @param shipAge 船龄
     * @param shipType 船型
     * @return 船龄系数
     */
    private double calculateShipAgeCoefficientForCoastal(double shipAge, String shipType) {
        if (shipType.equalsIgnoreCase("客船")) {
            if (shipAge >= 10 && shipAge <= 18) return 1.0;
            if (shipAge > 18 && shipAge <= 22) return 0.7;
            if (shipAge > 22 && shipAge <= 25) return 0.5;
            throw new IllegalArgumentException("沿海客船船龄超出范围: " + shipAge + "，沿海客船船龄范围为10-25年");
        } else {
            if (shipAge >= 15 && shipAge <= 23) return 1.0;
            if (shipAge > 23 && shipAge <= 27) return 0.7;
            if (shipAge > 27 && shipAge <= 30) return 0.5;
            throw new IllegalArgumentException("沿海其他类型船船龄超出范围: " + shipAge + "，沿海其他类型船船龄范围为15-30年");
        }
    }

    /**
     * 计算运行维护成本
     *
     * @param powerUnit 动力单元
     * @return 运行维护成本
     */
    private double calculateMaintenanceCost(Powerunit powerUnit) {
        double overhaulPeriod = powerUnit.getOverhaulPeriod();  // 大修周期，单位为h
        double serviceLifeInDays = powerUnit.getServiceLife() * 365 * 12;  // 使用年限换算为小时数
        double majorOverhaulCost = serviceLifeInDays / overhaulPeriod * powerUnit.getMajorOverhaulPrice();  // 大修成本
        double minorOverhaulCost = powerUnit.getMinorOverhaulPrice() * (0.7 * powerUnit.getFailureRate() * serviceLifeInDays);  // 小修成本
        // 根据燃料类型增加维护成本调整因子
        String fuelType = powerUnit.getFuelType();
        double maintenanceFactor = switch (fuelType) {
            case "绿色甲醇", "低硫油" -> 0.9; // 绿色甲醇和低硫油维护成本较低
            case "灰色甲醇", "高硫油" -> 1.1; // 灰色甲醇和高硫油维护成本较高
            default -> 1.0; // 其他燃料类型维持原始成本
        };
        return (majorOverhaulCost + minorOverhaulCost) * maintenanceFactor;  // 返回总的维护成本
    }
    /**
     * 计算运行维护成本（包括港口使用费）
     *
     * @param powerUnit 动力单元
     * @return 运行维护成本
     */
    private double calculateMaintenanceCostAddPoint(Powerunit powerUnit,Parameters parameter) {
        double overhaulPeriod = powerUnit.getOverhaulPeriod();  // 大修周期，单位为h
        double serviceLifeInDays = powerUnit.getServiceLife() * 365 * 12;  // 使用年限换算为小时数
        double majorOverhaulCost = serviceLifeInDays / overhaulPeriod * powerUnit.getMajorOverhaulPrice();  // 大修成本
        double minorOverhaulCost = powerUnit.getMinorOverhaulPrice() * (0.7 * powerUnit.getFailureRate() * serviceLifeInDays);  // 小修成本
        // 根据燃料类型增加维护成本调整因子
        String fuelType = powerUnit.getFuelType();
        double maintenanceFactor = switch (fuelType) {
            case "绿色甲醇", "低硫油" -> 0.9; // 绿色甲醇和低硫油维护成本较低
            case "灰色甲醇", "高硫油" -> 1.1; // 灰色甲醇和高硫油维护成本较高
            default -> 1.0; // 其他燃料类型维持原始成本
        };
        // 计算总维护成本（大修成本 + 小修成本） × 维护成本调整因子
        double totalMaintenanceCost = (majorOverhaulCost + minorOverhaulCost) * maintenanceFactor;
        // 计算港口使用费
        String segmentName = parameter.getSegment(); // 例如 "大连-天津"
        List<String> ports = parsePortsFromSegment(segmentName);
        CalculationUtils calculationUtils = new CalculationUtils();
        double portUsageCost = parameter.getWaterArea().equals("沿海") ?
                calculateBohaiPortFees(ports) * calculationUtils.calculateCargoTonnage(powerUnit, parameter):
                getTotalPortUsageFee() * calculationUtils.calculateCargoTonnage(powerUnit, parameter);
        // 新增水域系数（沿海1.2，内河1.0）
        double waterAreaFactor = parameter.getWaterArea().equals("沿海") ? 1.2 : 1.0;
        // 新增船舶类型系数（基于行业维护成本差异）
        double shipTypeFactor = switch(parameter.getShipType().toLowerCase()) {
            case "散货船" -> 1.05;  // 装卸磨损大[1,3]
            case "液货船" -> 1.25;  // 需特殊防腐处理[8]
            case "集装箱船" -> 1.15; // 频繁靠泊增加维护[4,6]
            case "客船" -> 1.3;    // 内饰设备维护成本高[7,8]
            case "滚装船" -> 1.18; // 跳板机构维护复杂
            case "渔船" -> 1.35;   // 恶劣作业环境[9]
            default -> 1.0;
        };
        // 最终成本 = (基础维护成本 × 燃料系数 + 港口费) × 水域系数 × 船型系数
        return  (totalMaintenanceCost + portUsageCost) * waterAreaFactor * shipTypeFactor;
    }

    /**
     * 获取所有港口的港口使用费总和(内河，长江下游水系)
     *
     * @return 港口使用费总和（元/吨）
     */
    public double getTotalPortUsageFee() {
        // 定义所有港口的港口使用费
        double[] portUsageFees = {
                20, // 九江港
                18, // 安庆港
                22, // 芜湖港
                15, // 马鞍山港
                25, // 南京港
                20, // 镇江港
                22, // 南通港
                30  // 上海港
        };
        // 计算总和
        double totalFee = 0;
        for (double fee : portUsageFees) {
            totalFee += fee;
        }
        return totalFee;
    }

    // 计算洗涤塔成本（高硫油）
    private double calculateScrubberCost(Parameters parameter) {
        double scrubberBaseCost = 500000; // 基础洗涤塔成本
        double scrubberCostPerTonnage = 10; // 每吨额外成本
        return scrubberBaseCost + scrubberCostPerTonnage * parameter.getShipTonnage();
    }

    // 计算绿色甲醇的环保补贴
    private double calculateGreenMethanolSubsidy(double fuelConsumptionPerKm,double fuelPrice) {
        // 假设年行驶里程为150000
        double annualMileage = 150000;
        // 绿色甲醇补贴率（假设补贴为10%的燃料价格）
        double subsidyRate = 0.1;
        // 计算补贴金额
        double subsidyAmount = subsidyRate * annualMileage * fuelConsumptionPerKm * fuelPrice;
        // 日志记录计算的补贴金额
        logger.info("绿色甲醇补贴计算: 年行驶里程: {}, 每公里消耗: {}, 补贴金额: {}", annualMileage, fuelConsumptionPerKm, subsidyAmount);
        return subsidyAmount;
    }

    // 计算灰色甲醇的碳排放成本
    private double calculateCarbonEmissionCost(Powerunit powerUnit, double fuelConsumptionPerKm) {
        double carbonTaxRate = 50; // 假设碳税为每吨50元
        double emissionFactor = powerUnit.getCarbonConversionFactor(); // 每吨燃料的碳排放因子
        double annualMileage = 150000; // 假设船舶年行驶里程为150000
        return carbonTaxRate * emissionFactor * annualMileage * fuelConsumptionPerKm;
    }
    //更新环渤海港口费用计算
    private double calculateBohaiPortFees(List<String> ports) {
        Map<String, Double> portFees = Map.of(
                "大连港", 25.0,
                "秦皇岛港", 20.0,
                "唐山港", 18.0,
                "天津港", 28.0,
                "青岛港", 30.0,
                "烟台港", 22.0
        );
        return ports.stream()
                .mapToDouble(port -> portFees.getOrDefault(port, 15.0))
                .sum();
    }

    /**
     * 计算LNG补贴总额（筛选有补贴的港口并累加）
     * @param ports 挂靠港口列表（如 ["天津港", "青岛港", "烟台港"]）
     * @return LNG补贴总额
     */
    private double calculateLNGSubsidy(List<String> ports, Powerunit powerUnit) {
        Map<String, Double> baseSubsidies = Map.of(
                "天津港", 800.0,
                "青岛港", 600.0
        );
        // 吨位系数
        double sizeFactor = switch (powerUnit.getApplicableShipTonnage()) {
            case "大型船舶" -> 1.5;
            case "中型船舶、大型船舶" -> 1.5;
            case "中型船舶" -> 1.2;
            case "小型船舶、中型船舶" -> 1.0;
            default -> 1.0;
        };
        return ports.stream()
                .filter(baseSubsidies::containsKey)
                .mapToDouble(port -> baseSubsidies.get(port) * sizeFactor)
                .sum();
    }

    // 新增方法：从航段名解析港口（例如 "大连-天津" -> ["大连港", "天津港"]）
    private List<String> parsePortsFromSegment(String segmentName) {
        String[] portNames = segmentName.split("-");
        return Arrays.stream(portNames)
                .map(name -> name + "港") // 补充"港"字（根据实际数据调整）
                .collect(Collectors.toList());
    }
}