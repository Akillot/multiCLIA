import json
import random
import sys

TOOLS = [
    {
        "name": "roll",
        "description": "Roll dice",
        "inputSchema": {
            "type": "object",
            "properties": {
                "sides": {"type": "integer", "description": "Sides of a die, 2-1000"},
                "count": {"type": "integer", "description": "How many dice, 1-100"},
            },
            "required": ["sides"],
        },
    },
    {
        "name": "flip",
        "description": "Flip a coin",
        "inputSchema": {"type": "object", "properties": {}},
    },
]


def roll(sides, count=1):
    if not 2 <= sides <= 1000 or not 1 <= count <= 100:
        raise ValueError("sides must be 2-1000 and count 1-100")
    values = [random.randint(1, sides) for _ in range(count)]
    if count == 1:
        return str(values[0])
    return f"{' + '.join(map(str, values))} = {sum(values)}"


def flip():
    return random.choice(["heads", "tails"])


ACTIONS = {"roll": roll, "flip": flip}


def call_tool(params):
    try:
        text = ACTIONS[params["name"]](**params.get("arguments", {}))
        return {"content": [{"type": "text", "text": text}]}
    except Exception as error:
        return {"content": [{"type": "text", "text": str(error)}], "isError": True}


def handle(method, params):
    if method == "initialize":
        return {
            "protocolVersion": params["protocolVersion"],
            "capabilities": {"tools": {}},
            "serverInfo": {"name": "dice", "version": "1.0.0"},
        }
    if method == "tools/list":
        return {"tools": TOOLS}
    if method == "tools/call":
        return call_tool(params)
    if method == "ping":
        return {}
    return None


for line in sys.stdin:
    message = json.loads(line)
    if "id" not in message:
        continue
    result = handle(message.get("method"), message.get("params", {}))
    response = {"jsonrpc": "2.0", "id": message["id"]}
    if result is None:
        response["error"] = {"code": -32601, "message": "Method not found"}
    else:
        response["result"] = result
    print(json.dumps(response), flush=True)
