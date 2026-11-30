package com.github.sparkzxl.generator;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.util.NumberUtil;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.generator.FastAutoGenerator;
import com.baomidou.mybatisplus.generator.IFill;
import com.baomidou.mybatisplus.generator.config.*;
import com.baomidou.mybatisplus.generator.config.TemplateType;
import com.baomidou.mybatisplus.generator.config.builder.CustomFile;
import com.baomidou.mybatisplus.generator.config.po.TableInfo;
import com.baomidou.mybatisplus.generator.config.rules.DateType;
import com.baomidou.mybatisplus.generator.config.rules.DbColumnType;
import com.baomidou.mybatisplus.generator.config.rules.NamingStrategy;
import com.baomidou.mybatisplus.generator.engine.FreemarkerTemplateEngine;
import com.baomidou.mybatisplus.generator.fill.Property;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.type.JdbcType;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Apollo 分层代码生成器，按数据库表与限界上下文生成交互、应用、基础设施与契约模板。
 *
 * @author zhouxinlei
 * @since 2022-03-02 18:59:08
 */
public class MybatisPlusGenerator {

    /**
     * 限界上下文映射
     * key: 序号  value: namespace/context
     */
    public static Map<String, String> getModuleMap() {
        Map<String, String> moduleMap = Maps.newLinkedHashMap();
        moduleMap.put("1", "administration/organization");
        moduleMap.put("2", "administration/identity");
        moduleMap.put("3", "administration/access");
        moduleMap.put("4", "administration/application");
        moduleMap.put("5", "administration/platform");
        moduleMap.put("6", "administration/sociallogin");
        moduleMap.put("7", "administration/authentication");
        moduleMap.put("8", "iam/observability");
        moduleMap.put("9", "iam/protocol");
        moduleMap.put("10", "protection/audit");
        moduleMap.put("11", "protection/mode");
        moduleMap.put("12", "protection/projection");
        moduleMap.put("13", "protection/task");
        moduleMap.put("14", "administration/principal");
        return moduleMap;
    }

    public static void main(String[] args) {
        maybeRunNonInteractive();
        extractCodeGenerator("authorization-server", "com.github.sparkzxl.oauth");
    }

    private static void extractCodeGenerator(String serverModule, String parentPackage) {
        String projectPath = System.getProperty("user.dir");
        AtomicReference<String> fullParentRef = new AtomicReference<>("");
        AtomicReference<String> contextRef = new AtomicReference<>("");

        // 数据源配置
        DataSourceConfig.Builder dataSourceBuilder = new DataSourceConfig
                .Builder("jdbc:mysql://127.0.0.1:3306/apollo_local_iam?serverTimezone=Asia/Shanghai&characterEncoding=UTF-8&useUnicode=true&useSSL=false&tinyInt1isBit=true",
                "root",
                "123456").typeConvertHandler((globalConfig, typeRegistry, metaInfo) -> {
            // Java 类型必须由 JDBC 类型决定，不能根据中文备注猜测。
            // 否则 state_version INT、updated_at DATETIME 会被“状态”备注误判成 Boolean。
            JdbcType jdbcType = metaInfo.getJdbcType();
            if (JdbcType.TINYINT == jdbcType) {
                return DbColumnType.INTEGER;
            } else if (JdbcType.SMALLINT == jdbcType) {
                return DbColumnType.BOOLEAN;
            }
            return typeRegistry.getColumnType(metaInfo);
        });

        // 全局配置
        BiConsumer<Function<String, String>, GlobalConfig.Builder> globalConfigBiConsumer = (scanner, builder) -> builder
                .outputDir(serverModule.concat("/src/main/java"))
                .author(scanner.apply("请输入作者名称？"))
                .enableSwagger()
                .dateType(DateType.TIME_PACK)
                .commentDate(DatePattern.NORM_DATETIME_PATTERN);

        // 包配置
        BiConsumer<Function<String, String>, PackageConfig.Builder> packageConfigBiConsumer = (scanner, builder) -> {
            String apply = scanner.apply("请输入模块序号？\n" +
                    "administration: 1.organization 2.identity 3.access 4.application 5.platform 6.sociallogin 7.authentication\n" +
                    "8.iam/observability 9.iam/protocol\n" +
                    "10.protection/audit 11.protection/mode 12.protection/projection 13.protection/task");
            if (!NumberUtil.isNumber(apply) || !getModuleMap().containsKey(apply)) {
                throw new RuntimeException("输入内容不合法");
            }
            String moduleValue = getModuleMap().get(apply);
            String context = moduleValue.substring(moduleValue.indexOf("/") + 1);
            String fullParent = parentPackage + "." + moduleValue.replace("/", ".");
            contextRef.set(context);
            fullParentRef.set(fullParent);
            String mapperPath = projectPath.concat("/").concat(serverModule).concat("/src/main/resources/mapper");
            Map<OutputFile, String> outputFileStringMap = Maps.newHashMap();
            outputFileStringMap.put(OutputFile.xml, mapperPath);
            builder.parent(fullParent)
                    .entity("infrastructure.entity")
                    .service("domain.repository")
                    .serviceImpl("infrastructure.repository")
                    .mapper("infrastructure.mapper")
                    .xml("mapper.xml")
                    .controller("interfaces")
                    .pathInfo(outputFileStringMap).build();
        };

        Consumer<TemplateConfig.Builder> templateConfigConsumer = (builder) -> builder
                .controller("/templates/ctx_controller.java")
                .service("/templates/ctx_service.java")
                .serviceImpl("/templates/ctx_serviceImpl.java");

        // 代码生成器
        FastAutoGenerator.create(dataSourceBuilder)
                .globalConfig(globalConfigBiConsumer).packageConfig(packageConfigBiConsumer)
                .strategyConfig(MybatisPlusGenerator::getStrategyConfig)
                .injectionConfig((scanner, builder) -> getInjectionConfig(fullParentRef.get(), contextRef.get(), serverModule, builder))
                .templateEngine(getTemplateEngine())
                .templateConfig(templateConfigConsumer)
                .execute();
    }

    /**
     * 模版引擎
     *
     * @return FreemarkerTemplateEngine
     */
    private static FreemarkerTemplateEngine getTemplateEngine() {
        return new FreemarkerTemplateEngine() {
            @Override
            protected void outputCustomFile(@org.jetbrains.annotations.NotNull List<CustomFile> customFiles,
                                            @org.jetbrains.annotations.NotNull TableInfo tableInfo,
                                            @org.jetbrains.annotations.NotNull Map<String, Object> objectMap) {
                String entityName = tableInfo.getEntityName();
                String parentPath = getPathInfo(OutputFile.parent);
                customFiles.forEach(file -> {
                    String filePath = StringUtils.isNotBlank(file.getFilePath()) ? file.getFilePath() : parentPath;
                    String fileName = filePath + File.separator + entityName + file.getFileName();
                    outputFile(new File(fileName), objectMap, file.getTemplatePath(), file.isFileOverride());
                });
            }
        };
    }

    public static CustomFile getFileConfig(String fileName, String packageName, String filePath, String templatePath) {
        CustomFile.Builder fileConfigBuilder = new CustomFile.Builder();
        fileConfigBuilder.fileName(fileName);
        fileConfigBuilder.packageName(packageName);
        fileConfigBuilder.filePath(filePath);
        fileConfigBuilder.templatePath(templatePath);
        fileConfigBuilder.enableFileOverride();
        return fileConfigBuilder.build();
    }

    /**
     * 注入配置
     *
     * @param fullParent  完整父包名（含限界上下文，如 com.github.sparkzxl.oauth.administration.organization）
     * @param context     限界上下文名（如 organization）
     * @param serverModule 服务端模块目录名
     * @param builder      注入构造
     */
    private static void getInjectionConfig(String fullParent, String context, String serverModule,
                                           InjectionConfig.Builder builder) {
        List<CustomFile> customFileList = Lists.newArrayList();
        Map<String, CustomFile> filePathMap = Maps.newHashMap();
        String projectPath = System.getProperty("user.dir");
        String packageNamePath = fullParent.replaceAll("\\.", "/");
        String serverPath = projectPath.concat("/").concat(serverModule).concat("/src/main/java/").concat(packageNamePath);

        // DTO / SaveDTO / UpdateDTO 模板配置（统一落 application/model）
        String modelPackage = fullParent.concat(".application.model");
        String modelDir = serverPath.concat("/application/model");
        CustomFile dtoFileConfig = getFileConfig("DTO.java", modelPackage, modelDir, "/templates/ctx_dto.java.ftl");
        customFileList.add(dtoFileConfig);
        filePathMap.put("dtoConfig", dtoFileConfig);

        CustomFile saveDtoConfig = getFileConfig("SaveDTO.java", modelPackage, modelDir, "/templates/ctx_save_dto.java.ftl");
        customFileList.add(saveDtoConfig);
        filePathMap.put("saveDtoConfig", saveDtoConfig);

        CustomFile updateDtoConfig = getFileConfig("UpdateDTO.java", modelPackage, modelDir, "/templates/ctx_update_dto.java.ftl");
        customFileList.add(updateDtoConfig);
        filePathMap.put("updateDtoConfig", updateDtoConfig);

        // VO 模板配置（与 DTO 同目录 application/model）
        CustomFile voFileConfig = getFileConfig("VO.java", modelPackage, modelDir, "/templates/ctx_vo.java.ftl");
        customFileList.add(voFileConfig);
        filePathMap.put("voConfig", voFileConfig);

        // convert 模板配置（application/convert）
        String convertPackage = fullParent.concat(".application.convert");
        CustomFile convertFileConfig = getFileConfig("Convert.java", convertPackage,
                serverPath.concat("/application/convert"), "/templates/ctx_convert.java.ftl");
        customFileList.add(convertFileConfig);
        filePathMap.put("convertConfig", convertFileConfig);

        // 应用服务 Service 接口 + ServiceImpl（同包 application/service）
        String appServicePackage = fullParent.concat(".application.service");
        String appServiceDir = serverPath.concat("/application/service");
        CustomFile insideServiceConfig = getFileConfig("Service.java", appServicePackage, appServiceDir, "/templates/ctx_inside_service.java.ftl");
        customFileList.add(insideServiceConfig);
        filePathMap.put("insideServiceConfig", insideServiceConfig);

        CustomFile insideServiceImplConfig = getFileConfig("ServiceImpl.java", appServicePackage, appServiceDir, "/templates/ctx_inside_serviceImpl.java.ftl");
        customFileList.add(insideServiceImplConfig);
        filePathMap.put("insideServiceImplConfig", insideServiceImplConfig);

        InjectionConfig injectionConfig = builder.beforeOutputFile((tableInfo, objectMap) -> {
                    objectMap.put("customizeConfig", filePathMap);
                    objectMap.put("context", context);
                })
                .customFile(customFileList)
                .build();
        System.out.println(injectionConfig);
    }

    /**
     * 策略配置
     *
     * @param scanner 输入
     * @param builder 策略构造
     */
    private static void getStrategyConfig(Function<String, String> scanner, StrategyConfig.Builder builder) {
        builder.addInclude(getTables(scanner.apply("请输入表名，多个英文逗号分隔？所有请输入【all】")))
                .addTablePrefix("sys_", "ext_")
                .entityBuilder()
                .enableLombok()
                .enableChainModel()
                .enableTableFieldAnnotation()
                .logicDeleteColumnName("is_delete")
                .logicDeletePropertyName("isDelete")
                .addTableFills(getTableFillList())
                .naming(NamingStrategy.underline_to_camel)
                .columnNaming(NamingStrategy.underline_to_camel)
                .idType(IdType.ASSIGN_ID)
                .enableFileOverride()
                .build()
                .mapperBuilder()
                .mapperAnnotation(Mapper.class)
                .enableFileOverride()
                .serviceBuilder()
                .formatServiceFileName("%sRepository")
                .formatServiceImplFileName("%sRepositoryImpl")
                .enableFileOverride()
                .build()
                .controllerBuilder()
                .enableRestStyle()
                .enableHyphenStyle()
                .enableFileOverride()
                .build();
    }

    private static @NotNull List<IFill> getTableFillList() {
        List<IFill> propertyList = Lists.newArrayList();
        Property tenantIdProperty = new Property("tenantId", FieldFill.INSERT);
        propertyList.add(tenantIdProperty);
        Property createDateTimeProperty = new Property("createdAt", FieldFill.INSERT);
        propertyList.add(createDateTimeProperty);
        Property createNameProperty = new Property("createdBy", FieldFill.INSERT);
        propertyList.add(createNameProperty);
        Property modifyDateTimeProperty = new Property("updatedAt", FieldFill.INSERT_UPDATE);
        propertyList.add(modifyDateTimeProperty);
        Property modifyNameProperty = new Property("updatedBy", FieldFill.INSERT_UPDATE);
        propertyList.add(modifyNameProperty);
        return propertyList;
    }

    protected static List<String> getTables(String tables) {
        return "all".equals(tables) ? Collections.emptyList() : Arrays.asList(tables.split(","));
    }

    /**
     * 通过 system property 触发非交互式生成，跳过 Scanner 交互。
     *
     * <p>用法：
     * {@code java -Dgen.author=zhouxinlei -Dgen.moduleKey=8
 *   -Dgen.tables="sys_iam_event,sys_iam_event_retention_lease"
     *   -cp ... MybatisPlusGenerator}</p>
     */
    private static void maybeRunNonInteractive() {
        String moduleKey = System.getProperty("gen.moduleKey");
        String author = System.getProperty("gen.author");
        String tables = System.getProperty("gen.tables");
        if (moduleKey != null && author != null && tables != null) {
            extractCodeGeneratorNonInteractive(
                    System.getProperty("gen.moduleDir", "authorization-server"),
                    System.getProperty("gen.parentPackage", "com.github.sparkzxl.oauth"),
                    author, moduleKey, tables);
            System.exit(0);
        }
    }

    /**
     * 非交互式批量生成入口。
     *
     * <p>用于脚本化调用，跳过 Scanner 交互。参数顺序：
     * args[0] = author, args[1] = moduleKey, args[2] = 逗号分隔的表名。</p>
     *
     * @param args author, moduleKey, tables
     */
    public static void mainNonInteractive(String[] args) {
        if (args.length < 3) {
            throw new IllegalArgumentException(
                    "Usage: java MybatisPlusGenerator <author> <moduleKey> <table1,table2,...>");
        }
        extractCodeGeneratorNonInteractive(
                System.getProperty("gen.moduleDir", "authorization-server"),
                System.getProperty("gen.parentPackage", "com.github.sparkzxl.oauth"),
                args[0], args[1], args[2]);
    }

    private static void extractCodeGeneratorNonInteractive(String serverModule, String parentPackage,
                                                            String author, String moduleKey, String tables) {
        boolean adapterPersistence = "adapter".equalsIgnoreCase(System.getProperty("gen.profile"));
        String projectPath = System.getProperty("user.dir");
        AtomicReference<String> fullParentRef = new AtomicReference<>("");
        AtomicReference<String> contextRef = new AtomicReference<>("");

        DataSourceConfig.Builder dataSourceBuilder = new DataSourceConfig
                .Builder("jdbc:mysql://127.0.0.1:3306/apollo_local_iam?serverTimezone=Asia/Shanghai&characterEncoding=UTF-8&useUnicode=true&useSSL=false&tinyInt1isBit=true",
                "root",
                "123456").typeConvertHandler((globalConfig, typeRegistry, metaInfo) -> {
            JdbcType jdbcType = metaInfo.getJdbcType();
            if (JdbcType.TINYINT == jdbcType) {
                return DbColumnType.INTEGER;
            } else if (JdbcType.SMALLINT == jdbcType) {
                return DbColumnType.BOOLEAN;
            }
            return typeRegistry.getColumnType(metaInfo);
        });

        BiConsumer<Function<String, String>, GlobalConfig.Builder> globalConfigBiConsumer =
                (ignored, builder) -> builder
                        .outputDir(serverModule.concat("/src/main/java"))
                        .author(author)
                        .enableSwagger()
                        .dateType(DateType.TIME_PACK)
                        .commentDate(DatePattern.NORM_DATETIME_PATTERN);

        BiConsumer<Function<String, String>, PackageConfig.Builder> packageConfigBiConsumer =
                (ignored, builder) -> {
                    String moduleValue = getModuleMap().get(moduleKey);
                    if (moduleValue == null) {
                        throw new RuntimeException("Invalid moduleKey: " + moduleKey);
                    }
                    String context = moduleValue.substring(moduleValue.indexOf("/") + 1);
                    String fullParent = parentPackage + "." + moduleValue.replace("/", ".");
                    contextRef.set(context);
                    fullParentRef.set(fullParent);
                    String mapperPath = projectPath.concat("/").concat(serverModule).concat("/src/main/resources/mapper");
                    Map<OutputFile, String> outputFileStringMap = Maps.newHashMap();
                    outputFileStringMap.put(OutputFile.xml, mapperPath);
                    builder.parent(fullParent)
                            .entity("infrastructure.entity")
                            .service("domain.repository")
                            .serviceImpl("infrastructure.repository")
                            .mapper("infrastructure.mapper")
                            .xml("mapper.xml")
                            .controller("interfaces")
                            .pathInfo(outputFileStringMap).build();
                };

        Consumer<TemplateConfig.Builder> templateConfigConsumer = (builder) -> {
            builder.service("/templates/ctx_service.java")
                    .serviceImpl("/templates/ctx_serviceImpl.java");
            if (adapterPersistence) {
                builder.disable(TemplateType.CONTROLLER);
            } else {
                builder.controller("/templates/ctx_controller.java");
            }
        };

        final String finalTables = tables;
        FastAutoGenerator.create(dataSourceBuilder)
                .globalConfig(globalConfigBiConsumer).packageConfig(packageConfigBiConsumer)
                .strategyConfig((scanner, builder) -> getStrategyConfigNonInteractive(
                        finalTables, builder, adapterPersistence))
                .injectionConfig((scanner, builder) -> {
                    if (!adapterPersistence) {
                        getInjectionConfig(fullParentRef.get(), contextRef.get(), serverModule, builder);
                    } else {
                        builder.customFile(Collections.emptyList()).build();
                    }
                })
                .templateEngine(getTemplateEngine())
                .templateConfig(templateConfigConsumer)
                .execute();
    }

    private static void getStrategyConfigNonInteractive(String tables, StrategyConfig.Builder builder,
                                                       boolean adapterPersistence) {
        builder.addInclude(getTables(tables))
                .addTablePrefix("sys_", "ext_")
                .entityBuilder()
                .enableLombok()
                .enableChainModel()
                .enableTableFieldAnnotation()
                .logicDeleteColumnName("is_delete")
                .logicDeletePropertyName("isDelete")
                .addTableFills(getTableFillList())
                .naming(NamingStrategy.underline_to_camel)
                .columnNaming(NamingStrategy.underline_to_camel)
                .idType(IdType.ASSIGN_ID)
                .enableFileOverride()
                .build()
                .mapperBuilder()
                .mapperAnnotation(Mapper.class)
                .enableFileOverride()
                .serviceBuilder()
                .formatServiceFileName("%sRepository")
                .formatServiceImplFileName("%sRepositoryImpl")
                .enableFileOverride()
                .build()
                .controllerBuilder()
                .enableRestStyle()
                .enableHyphenStyle()
                .enableFileOverride()
                .build();
    }
}
