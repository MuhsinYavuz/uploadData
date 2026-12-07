package com.dataflow.customerimport.validation;

import org.springframework.stereotype.Component;

@Component
public class NationalIdValidator {

	public boolean isValid(String nationalId) {

		if (nationalId == null || !nationalId.matches("[1-9][0-9]{10}")) {
			return false;
		}

		int oddSum = 0;
		int evenSum = 0;
		int total = 0;

		for (int i = 0; i < 9; i++) {

			int digit = nationalId.charAt(i) - '0';

			if (i % 2 == 0) {
				oddSum += digit;
			} else {
				evenSum += digit;
			}

			total += digit;
		}

		int tenthDigit = nationalId.charAt(9) - '0';
		int eleventhDigit = nationalId.charAt(10) - '0';

		int expectedTenth = Math.floorMod(oddSum * 7 - evenSum, 10);

		if (expectedTenth != tenthDigit) {
			return false;
		}

		return (total + tenthDigit) % 10 == eleventhDigit;
	}
}