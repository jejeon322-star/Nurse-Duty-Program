"""Pairwise preference pilot. No patient or roster data is used."""
import argparse
import csv
import json
import random
import re
from pathlib import Path

import joblib
import numpy as np
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, log_loss
from sklearn.model_selection import GroupShuffleSplit
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler
from xgboost import XGBClassifier

OUTPUT = Path("data/model.joblib")
LABELS = ["단독 출근", "연속 휴무 쌍", "가장 긴 연속 근무", "주말 근무", "근무 전환", "E 다음 D"]

def features(s):
    if not re.fullmatch("[DEO]{14}", s):
        raise ValueError("Expected a 14-day DEO sequence")
    return np.array([
        sum(s[i-1]=='O' and s[i]!='O' and s[i+1]=='O' for i in range(1,13)),
        sum(x==y=='O' for x,y in zip(s,s[1:])),
        max(map(len,s.split("O"))),
        sum(s[i]!='O' for i in (5,6,12,13)),
        sum(x!=y and 'O' not in (x,y) for x,y in zip(s,s[1:])),
        s.count("ED")],dtype=float)

def synthetic():
    rng=random.Random(284)
    def pattern():
        parts=["DD","EE","DE","OO","OO","D","E","O","O"]
        rng.shuffle(parts)
        return "".join(parts)
    for i in range(80):
        weights=np.array([-1.4,0.7,-0.45,-rng.random(),-0.3,-2.0])
        for _ in range(25):
            a,b=pattern(),pattern()
            diff=(features(a)-features(b))@weights+rng.gauss(0,1.5)
            yield dict(participant=f"mock-{i}",a=a,b=b,choice="A" if diff>0 else "B")

def split(groups):
    idx=np.arange(len(groups))
    trainval,test=next(GroupShuffleSplit(n_splits=1,test_size=.2,random_state=31).split(idx,groups=groups))
    a,b=next(GroupShuffleSplit(n_splits=1,test_size=.25,random_state=41).split(trainval,groups=groups[trainval]))
    return trainval[a],trainval[b],test

def train(rows,source):
    data=[r for r in rows if r["choice"] in ("A","B")]
    groups=np.array([r["participant"] for r in data])
    if len(set(groups))<10 or len(data)<100:
        raise ValueError("Pilot minimum: 10 participant IDs and 100 non-tie votes")
    x=np.array([features(r["a"])-features(r["b"]) for r in data])
    y=np.array([int(r["choice"]=="A") for r in data])
    tr,val,te=split(groups)
    models={"LogisticRegression":make_pipeline(StandardScaler(),LogisticRegression()),
            "XGBoost":XGBClassifier(n_estimators=70,max_depth=3,n_jobs=2,random_state=7)}
    def evaluate(model,idx):
        p=prob(model,x[idx])
        return dict(accuracy=round(float(accuracy_score(y[idx],p>=.5)),4),
                    log_loss=round(float(log_loss(y[idx],p,labels=[0,1])),4))
    validation={}
    for name,m in models.items():
        m.fit(np.concatenate([x[tr],-x[tr]]),np.concatenate([y[tr],1-y[tr]]))
        validation[name]=evaluate(m,val)
    winner=min(validation,key=lambda k:validation[k]["log_loss"])
    report=dict(source=source,rows=len(data),excluded=len(rows)-len(data),groups=len(set(groups)),
                split=[len(tr),len(val),len(te)],validation=validation,winner=winner,test=evaluate(models[winner],te))
    return dict(model=models[winner],report=report)

def prob(model,x):
    return (model.predict_proba(x)[:,1]+1-model.predict_proba(-x)[:,1])/2

def compare(bundle,a,b):
    diff=features(a)-features(b)
    result=float(prob(bundle["model"],np.array([diff]))[0])
    return dict(report=bundle["report"],p=round(result,4),diff=dict(zip(LABELS,diff.tolist())))

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument("--votes",type=Path)
    args=parser.parse_args()
    if args.votes:
        with args.votes.open(encoding="utf-8-sig") as f:
            bundle=train(list(csv.DictReader(f)),"survey")
    else:
        bundle=train(list(synthetic()),"synthetic")
    OUTPUT.parent.mkdir(exist_ok=True)
    joblib.dump(bundle,OUTPUT)
    print(json.dumps(bundle["report"],indent=2))
