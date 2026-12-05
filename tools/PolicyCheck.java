package com.guard5g;

final class PolicyCheck {
    public static void main(String[] args) {
        Policy policy = new Policy();
        expect(null, policy.update("4G", true, 0));
        expect(0L, policy.deadline());
        policy.changedRadio();
        expect(null, policy.update("5G", true, 1000));
        expect(null, policy.update("5G", true, 11000));
        policy.changedRadio();
        expect(null, policy.update("4G", true, 12000));
        expect(null, policy.update("4G", true, 16999));
        expect("Switched to 4G", policy.update("4G", true, 17000));
        expect(null, policy.update("4G", true, 18000));
        policy.changedRadio();
        expect(null, policy.update("5G", true, 19000));
        policy.changedRadio();
        expect(null, policy.update("4G", true, 20000));
        policy.changedRadio();
        expect(null, policy.update("5G", true, 21000));
        expect("Recovered to reported 5G", policy.update("5G", true, 31000));
        policy.changedRadio();
        expect(null, policy.update("4G", true, 32000));
        expect(null, policy.update("4G", false, 36000));
        expect(null, policy.update("4G", true, 37000));
        expect(0L, policy.deadline());
        System.out.println("Policy checks passed");
    }

    private static void expect(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + " but got " + actual);
        }
    }
}
