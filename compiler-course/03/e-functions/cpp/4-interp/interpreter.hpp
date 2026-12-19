// 第 3E-4 步：解释执行——直接遍历（已经过语义分析的）AST 来运行程序。
//
// 运行时的关键结构是"调用栈"：每调用一次函数，压入一个栈帧(Frame)，
// 栈帧里有 frameSize 个槽位，变量按语义分析分配的 slot 存取：
//
//   main 调用 add(10, 4) 时：
//   ┌──────────────────────────┐
//   │ add : [a=10, b=4, sum=14] │  ← 栈顶，当前正在执行
//   ├──────────────────────────┤
//   │ main: [x=3, y=4, x=10]    │
//   └──────────────────────────┘
//
// 因为每次调用都有自己的栈帧，递归调用之间的同名变量互不影响。
#pragma once
#include <iostream>
#include <map>
#include <stdexcept>
#include <string>
#include <vector>
#include "ast.hpp"

struct RuntimeError : std::runtime_error {
    RuntimeError(int line, const std::string& msg)
        : std::runtime_error("runtime error at line " + std::to_string(line) + ": " + msg) {}
};

class Interpreter {
public:
    Interpreter(const Program& prog, bool trace = false) : trace_(trace) {
        for (auto& f : prog.functions) funcs_[f->name] = f.get();
    }

    int run() { return call("main", {}, 0); }

private:
    struct Frame {
        const Function* fn;
        std::vector<int> slots;
    };
    // 执行一条语句的结果：是否遇到了 return，以及返回值
    struct Flow {
        bool returned = false;
        int value = 0;
    };

    std::map<std::string, const Function*> funcs_;
    std::vector<Frame> stack_;
    bool trace_;
    static constexpr size_t kMaxDepth = 1000;

    std::string indent() const { return std::string(stack_.size() * 2, ' '); }

    int call(const std::string& name, const std::vector<int>& args, int line) {
        if (name == "print") {                                // 内置函数
            std::cout << (trace_ ? indent() + "print: " : "") << args[0] << "\n";
            return 0;
        }
        const Function* fn = funcs_.at(name);
        if (stack_.size() >= kMaxDepth) throw RuntimeError(line, "stack overflow (recursion too deep)");

        Frame frame{fn, std::vector<int>(fn->frameSize, 0)};
        for (size_t i = 0; i < args.size(); ++i) frame.slots[fn->params[i].slot] = args[i];   // 传参 = 拷贝到新栈帧
        if (trace_) {
            std::cout << indent() << "call " << name << "(";
            for (size_t i = 0; i < args.size(); ++i) std::cout << (i ? ", " : "") << fn->params[i].name << "=" << args[i];
            std::cout << ")   frame size " << fn->frameSize << "\n";
        }
        stack_.push_back(std::move(frame));
        Flow flow = exec(*fn->body);
        if (trace_) {
            std::cout << indent() << "return " << flow.value << " from " << name << "   frame [";
            for (size_t i = 0; i < stack_.back().slots.size(); ++i) std::cout << (i ? ", " : "") << stack_.back().slots[i];
            std::cout << "]\n";
        }
        stack_.pop_back();                                    // 栈帧销毁，局部变量随之消失
        return flow.value;
    }

    int& slot(int s) { return stack_.back().slots[s]; }

    Flow exec(const Stmt& s) {
        if (auto* b = dynamic_cast<const BlockStmt*>(&s)) {
            for (auto& st : b->stmts) {
                Flow f = exec(*st);
                if (f.returned) return f;                     // return 要一路跳出所有嵌套的块
            }
            return {};
        }
        if (auto* d = dynamic_cast<const DeclStmt*>(&s)) {
            slot(d->slot) = d->init ? eval(*d->init) : 0;
            return {};
        }
        if (auto* r = dynamic_cast<const ReturnStmt*>(&s)) {
            return {true, r->value ? eval(*r->value) : 0};
        }
        if (auto* e = dynamic_cast<const ExprStmt*>(&s)) {
            eval(*e->expr);
            return {};
        }
        return {};
    }

    int eval(const Expr& e) {
        if (auto* n = dynamic_cast<const NumberExpr*>(&e)) return n->value;
        if (auto* v = dynamic_cast<const VarExpr*>(&e)) return slot(v->slot);
        if (auto* a = dynamic_cast<const AssignExpr*>(&e)) return slot(a->slot) = eval(*a->value);
        if (auto* u = dynamic_cast<const UnaryExpr*>(&e)) return -eval(*u->operand);
        if (auto* b = dynamic_cast<const BinaryExpr*>(&e)) {
            int l = eval(*b->lhs), r = eval(*b->rhs);
            switch (b->op) {
                case '+': return l + r;
                case '-': return l - r;
                case '*': return l * r;
                case '/':
                    if (r == 0) throw RuntimeError(b->line, "division by zero");
                    return l / r;
            }
        }
        if (auto* c = dynamic_cast<const CallExpr*>(&e)) {
            std::vector<int> args;
            for (auto& a : c->args) args.push_back(eval(*a));   // 先在调用者的栈帧里算好实参
            return call(c->callee, args, c->line);
        }
        throw RuntimeError(e.line, "unknown expression");
    }
};
