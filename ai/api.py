import joblib
from fastapi import FastAPI
from pydantic import BaseModel, Field
from .model import compare, OUTPUT

app=FastAPI()
bundle=joblib.load(OUTPUT)

class Pair(BaseModel):
    a:str=Field(pattern="^[DEO]{14}$")
    b:str=Field(pattern="^[DEO]{14}$")

@app.post("/compare")
def predict(pair:Pair):
    return compare(bundle,pair.a,pair.b)
