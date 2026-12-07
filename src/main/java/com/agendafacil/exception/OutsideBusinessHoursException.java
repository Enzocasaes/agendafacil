package com.agendafacil.exception;

import java.time.LocalTime;

/** RN08: agendamento fora do horário de funcionamento → 422. */
public class OutsideBusinessHoursException extends BusinessRuleException {
    public OutsideBusinessHoursException(LocalTime opening, LocalTime closing) {
        super("O agendamento deve começar e terminar dentro do horário de funcionamento (" + opening + " às " + closing + ")");
    }
}
