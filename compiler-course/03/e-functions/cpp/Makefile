# 编译第 3E 讲的五个步骤：make        运行示例：make run
CXX      ?= g++
CXXFLAGS ?= -std=c++20 -Wall -Wextra -O1

STEPS := 1-parser/parse two-ast/ast 3-symbols/check 4-interp/run 5-ir/ir

all: $(STEPS)

%/parse %/ast %/check %/run %/ir: %/main.cpp %/*.hpp
	$(CXX) $(CXXFLAGS) -o $@ $<

run: all
	cd 1-parser  && ./parse ../../sample.c
	cd two-ast     && ./ast ../../sample.c
	cd 3-symbols && ./check ../../sample.c
	cd 3-symbols && ./check ../../errors.c || true
	cd 4-interp  && ./run -t ../../sample.c
	cd 5-ir      && ./ir ../../sample.c

clean:
	rm -f $(STEPS)

.PHONY: all run clean
