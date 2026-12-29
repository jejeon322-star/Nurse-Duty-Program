from .model import *
import pytest

def test_split():
    g=np.repeat(np.arange(50),4)
    a,b,c=[set(g[idx]) for idx in split(g)]
    assert not (a&b or b&c or a&c) and len(a|b|c)==50

def test_symmetry():
    rows=list(synthetic())
    b=train(rows,"synthetic")
    a,c=rows[0]["a"],rows[0]["b"]
    assert compare(b,a,c)["p"]+compare(b,c,a)["p"]==pytest.approx(1)
    assert compare(b,c,c)["p"]==.5
    assert b['report']['rows']==2000

def test_reject():
    with pytest.raises(ValueError):features("NOT_A_ROSTER")
    with pytest.raises(ValueError):train([],"survey")
