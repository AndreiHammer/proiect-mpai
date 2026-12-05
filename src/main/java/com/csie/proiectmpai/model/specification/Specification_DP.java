package com.csie.proiectmpai.model.specification;

@FunctionalInterface
public interface Specification_DP<T> {

    boolean isSatisfiedBy(T candidate);

    default Specification_DP<T> and(Specification_DP<T> other) {
        return candidate -> this.isSatisfiedBy(candidate) && other.isSatisfiedBy(candidate);
    }

    default Specification_DP<T> or(Specification_DP<T> other) {
        return candidate -> this.isSatisfiedBy(candidate) || other.isSatisfiedBy(candidate);
    }

    default Specification_DP<T> not() {
        return candidate -> !this.isSatisfiedBy(candidate);
    }

    static <T> Specification_DP<T> alwaysTrue() {
        return candidate -> true;
    }
}
