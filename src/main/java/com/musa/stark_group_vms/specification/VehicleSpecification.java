package com.musa.stark_group_vms.specification;

import com.musa.stark_group_vms.entity.Driver;
import com.musa.stark_group_vms.entity.Vehicle;
import com.musa.stark_group_vms.enums.FuelType;
import com.musa.stark_group_vms.enums.VehicleStatus;
import com.musa.stark_group_vms.enums.VehicleType;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class VehicleSpecification {

    private VehicleSpecification() {
        // Utility class
    }

    public static Specification<Vehicle> withFilters(
            String search,
            VehicleType vehicleType,
            FuelType fuelType,
            VehicleStatus status
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.trim().isEmpty()) {
                String pattern = "%" + escapeLike(search.trim().toLowerCase(Locale.ROOT)) + "%";
                Join<Vehicle, Driver> driverJoin = root.join("driver", JoinType.LEFT);
                Predicate searchPredicate = cb.or(
                        cb.like(cb.lower(root.get("vehicleNumber")), pattern, '\\'),
                        cb.like(cb.lower(root.get("brand")), pattern, '\\'),
                        cb.like(cb.lower(root.get("model")), pattern, '\\'),
                        cb.like(cb.lower(root.get("driverName")), pattern, '\\'),
                        cb.like(cb.lower(driverJoin.get("name")), pattern, '\\')
                );
                predicates.add(searchPredicate);
            }

            if (vehicleType != null) {
                predicates.add(cb.equal(root.get("vehicleType"), vehicleType));
            }

            if (fuelType != null) {
                predicates.add(cb.equal(root.get("fuelType"), fuelType));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static String escapeLike(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
