package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import com.github.sparkzxl.oauth.sharedkernel.common.AttributeCondition;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Extended属性所有者过滤器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
class ExtendedAttributeOwnerFilterTest {

    @Test
    void intersectsOwnerIdsForMultipleAttributeConditions() {
        IService<TestAttribute> repository = mock(IService.class);
        TestAttributeHandler handler = new TestAttributeHandler(repository);
        when(repository.list(any(QueryWrapper.class)))
                .thenReturn(Arrays.asList(new TestAttribute(1L), new TestAttribute(2L)),
                        Arrays.asList(new TestAttribute(2L), new TestAttribute(3L)));

        List<Long> result = handler.findOwnerIds(Arrays.asList(
                condition("department", 1, "dev"),
                condition("employee_no", 1, "E001")));

        assertThat(result).containsExactly(2L);
    }

    @Test
    void validatesAllConditionsBeforeQuerying() {
        IService<TestAttribute> repository = mock(IService.class);
        TestAttributeHandler handler = new TestAttributeHandler(repository);

        assertThatIllegalArgumentException().isThrownBy(() -> handler.findOwnerIds(Arrays.asList(
                        condition("department", 1, "dev"),
                        condition("employee_no", 1, " "))))
                .withMessage("Attribute query condition [EQ] requires an actual value");

        verifyNoInteractions(repository);
    }

    @Test
    void returnsEmptyListForEmptyConditions() {
        IService<TestAttribute> repository = mock(IService.class);
        TestAttributeHandler handler = new TestAttributeHandler(repository);

        assertThat(handler.findOwnerIds(Collections.emptyList())).isEmpty();

        verifyNoInteractions(repository);
    }

    private static AttributeCondition condition(String fieldCode, Integer type, String actualValue) {
        AttributeCondition condition = new AttributeCondition();
        condition.setFieldCode(fieldCode);
        condition.setCondition(type);
        condition.setActualValue(actualValue);
        return condition;
    }

    /**
     * Test属性。
     *
     * @author zhouxinlei
     * @since 2026-08-16
     */
    private static final class TestAttribute {
        private final Long ownerId;
        private final String fieldCode = "fc";
        private final String fieldValue = "fv";

        private TestAttribute(Long ownerId) {
            this.ownerId = ownerId;
        }

        private Long getOwnerId() {
            return ownerId;
        }

        private String getFieldCode() {
            return fieldCode;
        }

        private String getFieldValue() {
            return fieldValue;
        }
    }

    /**
     * Test属性处理器。
     *
     * @author zhouxinlei
     * @since 2026-08-16
     */
    private static final class TestAttributeHandler extends AbstractExtendedAttributeHandler<TestAttribute> {
        private final IService<TestAttribute> repository;

        private TestAttributeHandler(IService<TestAttribute> repository) {
            this.repository = repository;
        }

        @Override
        protected IService<TestAttribute> getAttributeRepository() {
            return repository;
        }

        @Override
        protected Function<TestAttribute, Long> ownerIdExtractor() {
            return TestAttribute::getOwnerId;
        }

        @Override
        protected String ownerIdColumn() {
            return "owner_id";
        }

        @Override
        protected String fieldCodeOf(TestAttribute row) {
            return row.getFieldCode();
        }

        @Override
        protected String fieldValueOf(TestAttribute row) {
            return row.getFieldValue();
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public String templateCode() {
            return "test";
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void saveAttribute(com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.ExtendedAttribute extendedAttribute) {
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void deleteByOwnerId(Long id) {
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void deletePhysicalByOwnerId(Long id) {
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void deleteByOwnerIds(List<Long> idList) {
        }
    }
}
