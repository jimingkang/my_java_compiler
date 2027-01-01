// 一把锁、两个线程：看 synchronized 抢不到锁时，线程怎样一路睡到内核里，
// 又怎样被叫醒。讲解见 docs/mjvm-JVM内存区与多线程.md 第 6 节。
//
//   mjvm -v -cp 目录 Handoff
class Holder extends Thread {
    public void run() {
        synchronized (Handoff.lock) {
            System.out.println("holder: got the lock, sleeping 200 ms");
            try {
                Thread.sleep(200);          // 睡眠时不放锁
            } catch (InterruptedException e) {
            }
            System.out.println("holder: releasing");
        }
    }
}

class Blocked extends Thread {
    public void run() {
        System.out.println("blocked: trying");
        synchronized (Handoff.lock) {
            System.out.println("blocked: got the lock");
        }
    }
}

public class Handoff {
    static final Object lock = new Object();

    public static void main(String[] args) throws InterruptedException {
        Thread h = new Holder();
        Thread b = new Blocked();
        h.setName("holder");
        b.setName("blocked");
        h.start();
        Thread.sleep(50);                   // 让 holder 先拿到锁
        b.start();
        h.join();
        b.join();
        System.out.println("main: both joined");
    }
}
