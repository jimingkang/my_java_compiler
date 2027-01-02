# mjvm 开发机版：make 编译，make test 和真 java 对照，make run C=Counter 运行。
#
#   make run C=Areas F="-areas -trace"     打印内存区和每条字节码
#   make run C=Garbage F="-Xmx1m -verbose:gc"   看每次 GC
#   make run C=Handoff F=-v                打印加载、线程、锁的过程
#
# 在 xv6 里运行见 README.md。

B := build
CC ?= cc
CFLAGS ?= -O2 -g -Wall -Wextra -Wno-unused-parameter -Wno-missing-field-initializers
# 也可以换成自己写的编译器：make B=build-mjavac JAVAC=../mjavac/mjavac.sh
JAVAC ?= javac --release 8 -nowarn -Xlint:-options
SRCS := $(wildcard examples/*.java)
# 输出固定、能逐字比较的程序（Counter 丢失的次数、ProdCons 的分配每次不同）
SAME := Hello Figures Flow Interrupts SyncRules Areas Handoff Garbage
# 每次分配前都先做一次 GC，回收掉的内存填 0xdd：错杀一个活对象马上就会出错
STRESS := Hello Figures Flow Interrupts SyncRules Areas Handoff

.PHONY: all run test
all: $(B)/mjvm $(B)/classes/.stamp

$(B)/mjvm: vm/mjvm.c vm/gc.h vm/safepoint.h vm/inspect.h vm/plat_host.c vm/plat.h
	@mkdir -p $(B)
	$(CC) $(CFLAGS) -pthread -o $@ vm/mjvm.c vm/plat_host.c

$(B)/classes/.stamp: $(SRCS)
	@mkdir -p $(B)/classes
	$(JAVAC) -d $(B)/classes $(SRCS)
	@touch $@

run: all
	@$(B)/mjvm $(F) -cp $(B)/classes $(C)

test: all
	@set -e; for c in $(SAME); do \
	  java -cp $(B)/classes $$c > $(B)/$$c.java.txt; \
	  $(B)/mjvm -cp $(B)/classes $$c > $(B)/$$c.mjvm.txt; \
	  cmp $(B)/$$c.java.txt $(B)/$$c.mjvm.txt; echo "ok $$c"; \
	done; \
	$(B)/mjvm -cp $(B)/classes Counter > $(B)/Counter.txt; \
	test $$(grep -c 'synchronized.*= 80000' $(B)/Counter.txt) = 2; echo "ok Counter"; \
	$(B)/mjvm -cp $(B)/classes ProdCons | grep -q 'total=750500  OK'; echo "ok ProdCons"; \
	$(B)/mjvm -Xmx1m -cp $(B)/classes Garbage | cmp - $(B)/Garbage.java.txt; echo "ok Garbage -Xmx1m"; \
	for c in $(STRESS); do \
	  $(B)/mjvm -gcstress -Xmx1m -cp $(B)/classes $$c | cmp - $(B)/$$c.java.txt; echo "ok $$c -gcstress"; \
	done
