"""Vygeneruje textúry a modely bloku Burza (dvojblok a predmet).

Použitie: python3 tools/art/gen_exchange_assets.py [koreň] [--no-models]
Modely stavia headless Blockbench (tools/mcp/blockbench.sh), rovnako ako gen_market_assets.py.
"""
import sys
from pathlib import Path

import exchange_models
import gen_bank_assets as bank
from gen_market_assets import tall_item_model


def main():
    root = Path(sys.argv[1] if len(sys.argv) > 1 and not sys.argv[1].startswith("--") else ".").resolve()
    with_models = "--no-models" not in sys.argv
    bank.bank_models.MODELS = exchange_models.MODELS
    for name in exchange_models.MODELS:
        print(name, bank.build_model(root, name, with_models)[:300].replace("\n", " "))
    if with_models:
        tall_item_model(root, "exchange", "exchange_lower", "exchange_upper")


if __name__ == "__main__":
    main()
