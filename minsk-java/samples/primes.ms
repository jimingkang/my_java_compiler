// 打印 two 到 50 之间的质数，并数一数有多少个

var count = 0

function isPrime(n: int): bool
{
    for i = two to n - 1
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

for n = two to 50
{
    if isPrime(n)
        report(n)
}
