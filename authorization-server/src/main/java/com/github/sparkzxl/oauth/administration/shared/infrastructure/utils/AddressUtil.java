package com.github.sparkzxl.oauth.administration.shared.infrastructure.utils;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @author leo
 * @version v1.0.0
 * @Description : 地址解析工具类
 * @Create on : 2024/8/19 17:58
 * @since 2026-07-20
 **/
public class AddressUtil {

    private AddressUtil() {
    }

    /**
     * 从地址串中解析提取出省市区等信息
     *
     * @param address 地址信息
     * @return 解析后的地址Map
     * <p>
     * address=上海市上海市黄浦区xxx街道, （province=上海市, city=上海市, county=黄浦区, address=xxx街道）
     * address=河南省郑州市中原区xxx村, （province=河南省, city=郑州市, county=中原区, address=xxx村）
     * address=西藏自治区拉萨市当雄县xxx村, （province=西藏自治区, city=拉萨市, county=当雄县, address=xxx村）
     * address=中国香港香港特别行政区中西区xxx街道, （province=中国香港, city=香港特别行政区, county=中西区, address=xxx街道）
     * address=宁夏回族自治区银川市临武市xxx村, （province=宁夏回族自治区, city=银川市, county=临武市, address=xxx村）
     * address=青海省玉树藏族自治州玉树市xxx村, （province=青海省, city=玉树藏族自治州, county=玉树市, address=xxx村）
     * address=海南省三沙市西沙群岛xxx村, （province=海南省, city=三沙市, county=西沙群岛, address=xxx村）
     * address=海南省琼海市嘉积镇xxx村, （province=海南省, city=琼海市, county=嘉积镇, address=xxx村）
     * address=海南省安定县定城镇xxx村, （province=海南省, city=安定县, county=定城镇, address=xxx村）
     * address=海南省儋州市国营八一总场xxx地址, （province=海南省, city=儋州市, county=国营八一总场, address=xxx地址）
     * address=海南省儋州市国营蓝洋农场xxx地址, （province=海南省, city=儋州市, county=国营蓝洋农场, address=xxx地址）
     * address=海南省五指山市常好乡xxx地址, （province=海南省, city=五指山市, county=常好乡, address=xxx地址）
     * address=甘肃省临夏回族自治州临夏市xxx村, （province=甘肃省, city=临夏回族自治州, county=临夏市, address=xxx村）
     * address=新疆维吾尔自治区博尔塔拉蒙古自治州精河县xxx村, （province=新疆维吾尔自治区, city=博尔塔拉蒙古自治州, county=精河县, address=xxx村）
     * address=黑龙江省大兴安岭地区呼玛县xxx村, （province=黑龙江省, city=大兴安岭地区, county=呼玛县, address=xxx村）
     * address=内蒙古自治区锡林郭勒盟西乌珠穆心旗xxx地址, （province=内蒙古自治区, city=锡林郭勒盟, county=西乌珠穆心旗, address=xxx地址）
     */
    public static Map<String, String> addressResolution(String address) {
        //1.地址的正则表达式
        String regex = "(?<province>[^省]+省|.+自治区|[^澳门]+澳门|[^香港]+香港|[^市]+市)?(?<city>[^自治州]+自治州|[^特别行政区]+特别行政区|[^市]+市|.*?地区|.*?行政单位|.+盟|市辖区|[^县]+县)(?<county>[^县]+县|[^市]+市|[^镇]+镇|[^区]+区|[^乡]+乡|.+场|.+旗|.+海域|.+岛)?(?<address>.*)";
        //2、创建匹配规则
        Matcher m = Pattern.compile(regex).matcher(address);
        String province = null;
        String city = null;
        String county = null;
        String detailAddress = null;
        Map<String, String> map = new HashMap<>(16);

        while (m.find()) {
            //加入省
            province = m.group("province");
            map.put("province", province == null ? "" : province.trim());
            //加入市
            city = m.group("city");
            map.put("city", city == null ? "" : city.trim());
            //加入区
            county = m.group("county");
            map.put("county", county == null ? "" : county.trim());
            //详细地址
            detailAddress = m.group("address");
            map.put("address", detailAddress == null ? "" : detailAddress.trim());
        }
        // 特殊处理
        if ("北京市".equals(city)) {
            map.put("province", "北京市");
            map.put("city", "市辖区");
        }
        if ("上海市".equals(city)) {
            map.put("province", "上海市");
            map.put("city", "市辖区");
        }
        if ("天津市".equals(city)) {
            map.put("province", "天津市");
            map.put("city", "市辖区");
        }
        return map;
    }
}

