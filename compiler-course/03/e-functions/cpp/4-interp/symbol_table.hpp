// 符号表：记录"名字 -> 它是什么"。
//
//   函数表（全局作用域）：add -> 返回 int，2 个参数
//   作用域栈（每个 { } 一层）：
//        [0] 函数参数     a -> slot 0, b -> slot 1
//        [1] 函数体       sum -> slot 2
//        [2] 内层块       ...
//
// 查变量时从栈顶（最内层）往下找，找到的第一个就是它——内层的同名变量会"遮蔽"外层。
// 离开一个 { } 时弹出栈顶，里面声明的变量随之失效。
#pragma once
#include <iostream>
#include <map>
#include <optional>
#include <string>
#include <vector>
#include "ast.hpp"

struct VarSymbol {
    std::string name;
    int slot;      // 在函数栈帧里的位置；解释器和中间代码都靠它找到变量
    int line;      // 声明在哪一行
};

struct FuncSymbol {
    std::string name;
    Type returnType;
    int arity;     // 参数个数（本语言所有参数都是 int，所以个数就是完整的签名）
    int line;
    bool builtin;
};

class SymbolTable {
public:
    explicit SymbolTable(bool trace = false) : trace_(trace) {
        funcs_["print"] = {"print", Type::Void, 1, 0, true};    // 内置函数
    }

    // ---- 函数 ----
    bool declareFunction(const FuncSymbol& f) { return funcs_.emplace(f.name, f).second; }
    const FuncSymbol* findFunction(const std::string& name) const {
        auto it = funcs_.find(name);
        return it == funcs_.end() ? nullptr : &it->second;
    }
    const std::map<std::string, FuncSymbol>& functions() const { return funcs_; }

    // ---- 变量和作用域 ----
    void beginFunction(const std::string& name) {
        nextSlot_ = 0;
        scopes_.clear();
        order_.clear();
        if (trace_) std::cout << "function " << name << ":\n";
    }
    int endFunction() { return nextSlot_; }    // 返回栈帧大小

    void enterScope() {
        scopes_.emplace_back();
        order_.emplace_back();
        if (trace_) std::cout << indent() << "enter scope " << scopes_.size() - 1 << "\n";
    }

    void exitScope() {
        if (trace_) {
            std::cout << indent() << "exit  scope " << scopes_.size() - 1 << "  {";
            bool first = true;
            for (auto& v : order_.back()) { std::cout << (first ? " " : ", ") << v; first = false; }
            std::cout << " }\n";
        }
        scopes_.pop_back();
        order_.pop_back();
    }

    // 在当前（最内层）作用域声明变量；同一层重名返回 nullopt
    std::optional<VarSymbol> declare(const std::string& name, int line) {
        auto& top = scopes_.back();
        if (top.count(name)) return std::nullopt;
        VarSymbol v{name, nextSlot_++, line};
        top[name] = v;
        order_.back().push_back(name + "@" + std::to_string(v.slot));
        if (trace_) std::cout << indent() << "  declare " << name << " -> slot " << v.slot << "  (line " << line << ")\n";
        return v;
    }

    // 从内向外查找
    const VarSymbol* lookup(const std::string& name) const {
        for (auto it = scopes_.rbegin(); it != scopes_.rend(); ++it) {
            auto f = it->find(name);
            if (f != it->end()) return &f->second;
        }
        return nullptr;
    }

    // 只看当前这一层，用来报告"同一作用域里重复声明"
    const VarSymbol* lookupCurrent(const std::string& name) const {
        auto f = scopes_.back().find(name);
        return f == scopes_.back().end() ? nullptr : &f->second;
    }

private:
    bool trace_;
    std::map<std::string, FuncSymbol> funcs_;
    std::vector<std::map<std::string, VarSymbol>> scopes_;
    std::vector<std::vector<std::string>> order_;   // 只用于打印：每层按声明顺序
    int nextSlot_ = 0;

    std::string indent() const { return std::string(scopes_.size() * 2, ' '); }
};
