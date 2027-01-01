package minsk.msi;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 标在方法上，这个方法就成了一条以 # 开头的 REPL 命令。对应原版的 MetaCommandAttribute。 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@interface MetaCommand {
    String name();

    String description();
}
