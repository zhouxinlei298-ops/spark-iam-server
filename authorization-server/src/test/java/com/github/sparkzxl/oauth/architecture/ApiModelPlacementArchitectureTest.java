package com.github.sparkzxl.oauth.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.util.Arrays;
import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * 对外数据模型（DTO / VO）落位守卫。
 *
 * <p>统一契约：HTTP 请求/响应模型与被多适配器共用的传输模型一律落在
 * {@code <子域>/application/model}，入参用 {@code *DTO}、出参用 {@code *VO}；
 * {@code interfaces} 只放控制器与适配器，{@code domain/model} 只放领域对象与值对象。</p>
 *
 * <p>例外只有两类，且必须显式登记：出站适配器对上游响应建模（不属于本服务对外契约），
 * 以及尚未抽出为跨子域共享契约的遗留模型。登记项一律带原因，抽取完成后同步删除。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-11
 */
@AnalyzeClasses(packages = "com.github.sparkzxl.oauth", importOptions = ImportOption.DoNotIncludeTests.class)
public class ApiModelPlacementArchitectureTest {

    /**
     * 明确允许的例外：出站适配器对上游响应的建模，不属于本服务对外契约。
     */
    private static final List<String> ALLOWED_EXCEPTIONS = Arrays.asList(
            "com.github.sparkzxl.oauth.administration.shared.infrastructure.client.AreaResponse");

    /**
     * 存量基线：仍落在 {@code domain/model} 且带 HTTP 文档注解的共享模型（bo/info/rpc/attribute 等）。
     *
     * <p>它们是 2022-2023 年代码生成器时代的产物，与 {@code CustomDTO}/{@code CustomVO} 同属待抽出的
     * 跨子域共享契约。本清单只减不增：新增带注解的 {@code domain/model} 类型会直接失败；某项完成迁移后
     * 必须同步从本清单删除，避免清单与代码长期不一致。</p>
     */
    private static final List<String> LEGACY_HTTP_MODELS_IN_DOMAIN_MODEL = Arrays.asList(
            "com.github.sparkzxl.oauth.administration.principal.domain.model.LoginUserInfo",
            "com.github.sparkzxl.oauth.administration.principal.domain.model.RoleMenuResource",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.bo.ApplicationResourceBO",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.bo.CustomProduct",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.bo.CustomProductField",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.bo.EnterpriseInfo",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.bo.OrganizationInfo",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleInfo",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleResource",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.bo.StationInfo",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.dto.CustomDTO",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.rpc.UserBasicInfo",
            "com.github.sparkzxl.oauth.administration.shared.domain.model.vo.CustomVO");

    @ArchTest
    static final ArchRule interfacesLayerCarriesNoApiModel =
            classes().that()
                    .resideInAPackage("com.github.sparkzxl.oauth..interfaces..")
                    .and(isApiModel())
                    .should()
                    .resideInAPackage("com.github.sparkzxl.oauth..application.model..")
                    .allowEmptyShould(true)
                    .because("interfaces 只放控制器与适配器，DTO/VO 必须落在 application/model");

    @ArchTest
    static final ArchRule apiModelsResideInApplicationModel =
            classes().that()
                    .resideInAPackage("com.github.sparkzxl.oauth..")
                    .and(isApiModel())
                    .should()
                    .resideInAPackage("com.github.sparkzxl.oauth..application.model..")
                    .because("对外数据模型统一落在 application/model，避免同一语义出现第二处契约");

    @ArchTest
    static final ArchRule domainModelCarriesNoHttpDocumentationAnnotations =
            classes().that()
                    .resideInAPackage("com.github.sparkzxl.oauth..domain.model..")
                    .should(haveNoHttpDocumentationAnnotation())
                    .because("domain/model 只放领域对象与值对象，不得承载 HTTP DTO 的文档注解"
                            + "（存量基线见 LEGACY_HTTP_MODELS_IN_DOMAIN_MODEL，只减不增）");

    private static DescribedPredicate<JavaClass> isApiModel() {
        return new DescribedPredicate<JavaClass>("对外数据模型（*DTO / *VO）") {
            @Override
            public boolean test(JavaClass javaClass) {
                if (ALLOWED_EXCEPTIONS.contains(javaClass.getName())
                        || LEGACY_HTTP_MODELS_IN_DOMAIN_MODEL.contains(javaClass.getName())) {
                    return false;
                }
                String simpleName = javaClass.getSimpleName();
                return simpleName.endsWith("DTO") || simpleName.endsWith("VO");
            }
        };
    }

    private static ArchCondition<JavaClass> haveNoHttpDocumentationAnnotation() {
        return new ArchCondition<JavaClass>("不含类级或字段级的 HTTP 文档注解") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (ALLOWED_EXCEPTIONS.contains(item.getName())
                        || LEGACY_HTTP_MODELS_IN_DOMAIN_MODEL.contains(item.getName())) {
                    return;
                }
                if (item.isAnnotatedWith(ApiModel.class)) {
                    events.add(SimpleConditionEvent.violated(item,
                            item.getFullName() + " 带有 @ApiModel，属于 interfaces 层的 HTTP 文档注解"));
                }
                for (JavaField field : item.getFields()) {
                    if (field.isAnnotatedWith(ApiModelProperty.class)) {
                        events.add(SimpleConditionEvent.violated(field,
                                item.getFullName() + " 的字段 " + field.getName()
                                        + " 带有 @ApiModelProperty，属于 interfaces 层的 HTTP 文档注解"));
                    }
                }
            }
        };
    }
}
