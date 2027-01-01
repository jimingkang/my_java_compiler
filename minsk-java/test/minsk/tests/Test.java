package minsk.tests;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/** 标记一个测试方法，由 {@link TestRunner} 用反射找出来执行。相当于原版用的 xUnit 的 [Fact] / [Theory]。 */
@Retention(RetentionPolicy.RUNTIME)
@interface Test {
}
