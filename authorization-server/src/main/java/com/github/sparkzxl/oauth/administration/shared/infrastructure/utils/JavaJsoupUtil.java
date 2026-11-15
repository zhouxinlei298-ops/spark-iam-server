package com.github.sparkzxl.oauth.administration.shared.infrastructure.utils;

import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.core.util.StrPool;
import com.github.sparkzxl.core.util.StrUtils;
import com.github.sparkzxl.core.util.TimeUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.domain.model.common.AreaModel;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

/**
 * JavaJsoup工具类。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public class JavaJsoupUtil {
    /**
     * 省
     */
    public static final String PROVINCE = "province";
    /**
     * 市
     */
    public static final String CITY = "city";
    /**
     * 区
     */
    public static final String COUNTY = "county";
    /**
     * 镇级
     */
    public static final String TOWN = "town";
    /**
     * 村级
     */
    public static final String VILLAGE = "village";
    /**
     * 公共路径url
     */
    private static final String url = "https://www.stats.gov.cn/sj/tjbz/tjyqhdmhcxhfdm/2023/";

    /**
     * 建立连接
     *
     * @param url URL参数
     * @return 处理结果
     */
    public static Document connect(String url) {
        if (url == null || url.isEmpty()) {
            throw new IllegalArgumentException("无效的url");
        }
        try {
            long millis = TimeUtil.toMillis(5, TimeUnit.SECONDS);
            return Jsoup.connect(url).userAgent("Mozilla/5.0").timeout((int) millis).get();
        } catch (IOException e) {
            System.out.println(url + "地址不存在");
            return null;
        }
    }

    /**
     * 获取所有的省份
     *
     * @param level 行政单位类别 1.省 2.市 3.区/县 4.乡镇 5.村
     * @return List<AreaModel>
     */
    public static List<AreaModel> getProvinces(int level) {
        List<AreaModel> sysAreas = new ArrayList<>();
        Document connect = connect(url + "index.html");
        Elements rowProvince = null;
        if (connect != null) {
            rowProvince = connect.select("tr.provincetr");
        }
        AtomicInteger sorts = new AtomicInteger(0);
        if (rowProvince != null) {
            for (Element provinceElement : rowProvince) {
                Elements select = provinceElement.select("a");
                for (Element province : select) {
                    String codUrl = province.select("a").attr("href");
                    String provinceCode = codUrl.replace(".html", "0000");
                    String name = province.text();
                    String universalStandardCode = codUrl.replace(".html", "0000000000");
                    Integer sort = sorts.getAndIncrement();
                    AreaModel provinceAreaModel = returnAreaModel(provinceCode, universalStandardCode, name, sort, "0", PROVINCE);
                    sysAreas.add(provinceAreaModel);
                    String provinceUrl = url + codUrl;
                    if (level >= 2) {
                        System.err.println("++++++++++++++++++++++++++开始获取" + name + "下属市区行政区划信息++++++++++++++++++++++++");
                        sysAreas.addAll(getCityList(provinceUrl, provinceCode, level));
                    }
                }
            }
        }
        return sysAreas;
    }


    /**
     * 启动应用。
     *
     * @param args args参数
     */
    public static void main(String[] args) {
        List<AreaModel> areaModelList = getProvinces(1);
        System.out.println(JsonUtils.getJson().toJson(areaModelList));
    }

    /**
     * 获取市行政区划信息
     *
     * @param provinceUrl 省份对应的地址
     * @param parentCode  需要爬取的省份行政区划（对于市的父级代码即为省行政区划）
     * @param level       行政单位类别 1.省 2.市 3.区/县 4.乡镇 5.村
     * @return List<AreaModel>
     */
    public static List<AreaModel> getCityList(String provinceUrl, String parentCode, int level) {
        List<AreaModel> sysAreas = new ArrayList<>();
        Document connect = connect(provinceUrl);
        Elements rowCity = null;
        if (connect != null) {
            rowCity = connect.select("tr.citytr");
        }
        if (rowCity != null) {
            AtomicInteger sorts = new AtomicInteger(0);
            for (Element cityElement : rowCity) {
                String codUrl = cityElement.select("a").attr("href");
                String name = cityElement.select("td").text();
                String[] split = name.split(StrPool.SPACE);
                String universalStandardCode = split[0];
                String cityCode = universalStandardCode.substring(0, 6);
                Integer sort = sorts.getAndIncrement();
                AreaModel city = returnAreaModel(cityCode, universalStandardCode, split[1], sort, parentCode, CITY);
                sysAreas.add(city);
                if (level >= 3) {
                    System.err.println("++++++++++++++++++++++++++开始获取" + name + "下属区县行政区划信息++++++++++++++++++++++++");
                    String cityUrl = url + codUrl;
                    List<AreaModel> countyList = getCountyList(cityUrl, cityCode, level);
                    if (CollectionUtils.isNotEmpty(countyList)) {
                        sysAreas.addAll(countyList);
                    }
                }
            }
        }
        return sysAreas;
    }

    /**
     * 获取区县行政区划信息
     *
     * @param cityUrl    城市对应的地址
     * @param parentCode 需要爬取的市行政区划（对于区县的父级代码即为市行政区划）
     * @param level      行政单位类别 1.省 2.市 3.区/县 4.乡镇 5.村
     * @return List<AreaModel>
     */
    public static List<AreaModel> getCountyList(String cityUrl, String parentCode, int level) {
        List<AreaModel> sysAreas = new ArrayList<>();
        Document connect = connect(cityUrl);
        Elements rowDown = null;
        if (connect != null) {
            rowDown = connect.select("tr.countytr");
        }
        if (rowDown != null) {
            AtomicInteger sorts = new AtomicInteger(0);
            for (Element downElement : rowDown) {
                String codUrl = downElement.select("a").attr("href");
                String name = downElement.select("td").text();
                String[] split = name.split(StrPool.SPACE);
                String universalStandardCode = split[0];
                String countyCode = universalStandardCode.substring(0, 6);
                Integer sort = sorts.getAndIncrement();
                //若不加此判断会数据不全
                AreaModel city = returnAreaModel(countyCode, universalStandardCode, split[1], sort, parentCode, COUNTY);
                sysAreas.add(city);
                if (level >= 4) {
                    if (StringUtils.isNotEmpty(codUrl)) {
                        String parentUrl = StrUtils.removeTrailingZeros(parentCode).concat(".html");
                        cityUrl = cityUrl.replace(parentUrl, "");
                        String countyUrl = cityUrl + codUrl;
                        System.err.println("++++++++++++++++++++++++++开始获取" + name + "下属镇级行政区划信息++++++++++++++++++++++++");
                        List<AreaModel> townList = getTownList(countyUrl, countyCode, level);
                        if (CollectionUtils.isNotEmpty(townList)) {
                            sysAreas.addAll(townList);
                        }
                    }
                }
            }
        }
        return sysAreas;
    }


    /**
     * 获取镇级行政区划信息
     *
     * @param countyUrl  区县对应的地址
     * @param parentCode 需要爬取的市行政区划（对于镇级的父级代码即为区县行政区划）
     * @param level      行政单位类别 1.省 2.市 3.区/县 4.乡镇 5.村
     * @return List<AreaModel>
     */
    public static List<AreaModel> getTownList(String countyUrl, String parentCode, int level) {
        List<AreaModel> sysAreas = new ArrayList<>();
        Document connect = connect(countyUrl);
        Elements rowDown = null;
        if (connect != null) {
            rowDown = connect.select("tr.towntr");
        }
        if (rowDown != null) {
            AtomicInteger sorts = new AtomicInteger(0);
            for (Element downElement : rowDown) {
                String codUrl = downElement.select("a").attr("href");
                String name = downElement.select("td").text();
                String[] split = name.split(StrPool.SPACE);
                String universalStandardCode = split[0];
                String townCode = universalStandardCode.substring(0, 9);
                Integer sort = sorts.getAndIncrement();
                AreaModel city = returnAreaModel(townCode, universalStandardCode, split[1], sort, parentCode, TOWN);
                sysAreas.add(city);
                if (level >= 5) {
                    String parentUrl = StrUtils.removeTrailingZeros(parentCode).concat(".html");
                    countyUrl = countyUrl.replace(parentUrl, "");
                    String townUrl = countyUrl + codUrl;
                    System.err.println("++++++++++++++++++++++++++开始获取" + name + "下属村级行政区划信息++++++++++++++++++++++++");
                    List<AreaModel> villageList = getVillageList(townUrl, townCode);
                    if (CollectionUtils.isNotEmpty(villageList)) {
                        sysAreas.addAll(villageList);
                    }
                }
            }
        }
        return sysAreas;
    }


    /**
     * 获取村级行政区划信息
     *
     * @param townUrl    镇级对应的地址
     * @param parentCode 需要爬取的市行政区划（对于区县的父级代码即为市行政区划）
     * @return List<AreaModel>
     */
    public static List<AreaModel> getVillageList(String townUrl, String parentCode) {
        List<AreaModel> sysAreas = new ArrayList<>();
        Document connect = connect(townUrl);
        Elements rowDown = null;
        if (connect != null) {
            rowDown = connect.select("tr.villagetr");
        }
        if (rowDown != null) {
            AtomicInteger sorts = new AtomicInteger(0);
            for (Element downElement : rowDown) {
                String name = downElement.select("td").text();
                String[] split = name.split(StrPool.SPACE);
                String areaCode = split[0];
                Integer sort = sorts.getAndIncrement();
                AreaModel city = returnAreaModel(areaCode, areaCode, split[2], sort, parentCode, VILLAGE);
                sysAreas.add(city);
            }
        }
        return sysAreas;
    }

    /**
     * return地区模型。
     *
     * @param addrCode              addr编码参数
     * @param universalStandardCode universalStandard编码参数
     * @param addrName              addr名称参数
     * @param sort                  sort参数
     * @param patentCode            patent编码参数
     * @param level                 level参数
     * @return 处理结果
     */
    public static AreaModel returnAreaModel(String addrCode, String universalStandardCode,
                                            String addrName, Integer sort,
                                            String patentCode, String level) {
        AreaModel areaModel = new AreaModel();
        areaModel.setId(addrCode);
        areaModel.setUniversalStandardCode(universalStandardCode);
        areaModel.setLabel(addrName);
        areaModel.setParentId(patentCode);
        areaModel.setLevel(level);
        areaModel.setSort(sort);
        return areaModel;
    }
}
