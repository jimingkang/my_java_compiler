// 打印 2 到 50 之间的质数，并数一数有多少个

var count = 0

function isPrime(n: int): bool
{
    for i = 2 to n - 1
    {
        if n / i * i == n
            return false
    }
    return true
}

function report(n: int)
{
    count += 1
    print(string(count) + ": " + string(n))
}

for n = 2 to 50
{
    if isPrime(n)
        report(n)
}
