package _thYearProjectManagamentSystemGroup20.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

public enum PresentationRoom {
    ROOM_101(101),
    ROOM_102(102),
    ROOM_103(103);

    private final int number;

    PresentationRoom(int number) {
        this.number = number;
    }

    public int getNumber() {
        return number;
    }

    public static PresentationRoom fromNumber(int number) {
        for (PresentationRoom room : values()) {
            if (room.number == number) {
                return room;
            }
        }
        throw new IllegalArgumentException("Choose a room from the list.");
    }

    @Converter
    public static class NumberConverter implements AttributeConverter<PresentationRoom, Integer> {
        @Override
        public Integer convertToDatabaseColumn(PresentationRoom room) {
            return room == null ? null : room.getNumber();
        }

        @Override
        public PresentationRoom convertToEntityAttribute(Integer number) {
            return number == null ? null : PresentationRoom.fromNumber(number);
        }
    }
}
