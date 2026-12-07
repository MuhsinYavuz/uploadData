#!/usr/bin/env python3
"""Generate deterministic synthetic CSV fixtures for customer-import-service."""

import argparse
import csv
from datetime import date, datetime, timedelta
from pathlib import Path
from random import Random

HEADERS = (
    "Customer ID", "First Name", "Last Name", "National ID",
    "Email", "Phone", "Birth Date", "Created Date",
)
MAX_ROWS = 1_000_000
FIRST_NAMES = (
    "Ada", "Ahmet", "Aylin", "Aslı", "Ayşe", "Bahar", "Baran", "Başak", "Berk", "Burak",
    "Cansu", "Can", "Cem", "Çağla", "Deniz", "Derya", "Dilan", "Doğa", "Ece", "Efe",
    "Ela", "Elif", "Emir", "Emre", "Eren", "Esra", "Fatma", "Gizem", "Gökçe", "Gökhan",
    "Hakan", "Hülya", "İrem", "Kaan", "Kerem", "Leyla", "Mert", "Nil", "Onur", "Özge",
    "Pelin", "Selin", "Selim", "Serkan", "Sinem", "Şule", "Tuğba", "Umut", "Yasemin", "Zeynep",
)
LAST_NAMES = (
    "Acar", "Akarsu", "Akın", "Aksoy", "Arslan", "Aslan", "Aydın", "Aydoğdu", "Bulut", "Can",
    "Çelik", "Çetin", "Çınar", "Demir", "Deniz", "Doğan", "Durmaz", "Ergin", "Ersoy", "Ertürk",
    "Güneş", "Gür", "Kaplan", "Kara", "Karaca", "Kaya", "Keskin", "Koç", "Korkmaz", "Kurt",
    "Özdemir", "Öztürk", "Polat", "Sarı", "Sezer", "Soylu", "Şahin", "Tekin", "Toprak", "Turan",
    "Uçar", "Uslu", "Ünal", "Yalçın", "Yavuz", "Yıldırım", "Yıldız", "Yılmaz", "Yüce", "Zorlu",
)
PHONE_AREAS = ("202", "212", "213", "303", "312", "415", "617", "646", "702", "917")
EMAIL_DOMAINS = ("example.test", "demo.test", "sample.test")
TURKISH_TO_ASCII = str.maketrans("ÇĞİIÖŞÜçğıöşü", "CGIIOSUcgiosu")


def national_id(index: int) -> str:
    # A synthetic sequence with valid check digits. It does not use a real identity dataset.
    prefix = str(970_000_000 + index)
    odd_sum = sum(int(digit) for digit in prefix[::2])
    even_sum = sum(int(digit) for digit in prefix[1::2])
    tenth = (7 * odd_sum - even_sum) % 10
    eleventh = (odd_sum + even_sum + tenth) % 10
    return f"{prefix}{tenth}{eleventh}"


def customer_row(index: int, rng: Random) -> list[str]:
    first_name = rng.choice(FIRST_NAMES)
    last_name = rng.choice(LAST_NAMES)
    local_part = f"{first_name}.{last_name}.{index}".translate(TURKISH_TO_ASCII).lower()
    birth = date(1950, 1, 1) + timedelta(days=rng.randrange(20_089))
    created = datetime(2020, 1, 1) + timedelta(seconds=rng.randrange(189_388_800))
    row = [
        f"DEMO-{index:07d}",
        first_name,
        last_name,
        national_id(index),
        f"{local_part}@{rng.choice(EMAIL_DOMAINS)}",
        f"+1{rng.choice(PHONE_AREAS)}555{rng.randrange(100, 200):04d}",
        birth.isoformat(),
        created.isoformat(timespec="seconds") + "Z",
    ]
    if index % 20 == 0:
        case = (index // 20 - 1) % 4
        if case == 0:
            row[4] = "invalid-email"
        elif case == 1:
            row[6] = "1980-02-31"
        elif case == 2:
            row[1] = ""
        else:
            row[3] = row[3][:-1] + str((int(row[3][-1]) + 1) % 10)
    return row


def generate(output: Path, row_count: int) -> None:
    output.parent.mkdir(parents=True, exist_ok=True)
    rng = Random(20261206)
    with output.open("w", encoding="utf-8-sig", newline="") as stream:
        writer = csv.writer(stream, lineterminator="\n")
        writer.writerow(HEADERS)
        row: list[str] = []
        for index in range(1, row_count + 1):
            if index % 20 != 19:
                row = customer_row(index, rng)
            writer.writerow(row)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--rows", type=int, default=10_000, help="number of data rows, excluding the header")
    parser.add_argument("--output", type=Path, required=True, help="output CSV path (overwrites if it exists)")
    args = parser.parse_args()
    if not 1 <= args.rows <= MAX_ROWS:
        parser.error(f"--rows must be between 1 and {MAX_ROWS:,}")
    generate(args.output, args.rows)


if __name__ == "__main__":
    main()
