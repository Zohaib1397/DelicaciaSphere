"""Checks that every name in a list finds a drawing: python3 art/check.py foods.txt drinks.txt"""
import sys

from build import FOODS, MEALS, DRINKS, find, table

foods, drinks = (open(f).read().splitlines() for f in sys.argv[-2:])
missing = [n for n in foods if not find(n, table('food', FOODS), table('meal', MEALS))] + [n for n in drinks if not find(n, table('drink', DRINKS))]
for n in foods:
    print(f'{n} > {(find(n, table("food", FOODS), table("meal", MEALS)) or "-").split("_", 1)[-1]}', end='; ')
print()
for n in drinks:
    print(f'{n} > {(find(n, table("drink", DRINKS)) or "-").split("_", 1)[-1]}', end='; ')
print('\nMISSING:', missing)
sys.exit(bool(missing))
