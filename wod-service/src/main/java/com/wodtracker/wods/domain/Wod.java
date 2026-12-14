package com.wodtracker.wods.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Workout of the day. Only approved WODs are visible to athletes. */
@Entity
@Table(name = "wods")
@Getter
@Setter
@NoArgsConstructor
public class Wod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WodType type;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private boolean approved = true;

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Wod wod)) {
            return false;
        }
        return id != null && id.equals(wod.id);
    }

    @Override
    public int hashCode() {
        return Wod.class.hashCode();
    }
}
