# slowline.py <listen> <to> <ms> <spread>: passes a connection on, late and unevenly, but in order
import asyncio, random, sys
listen, to, ms, spread = map(int, sys.argv[1:5])
async def pump(r, w):
    q = asyncio.Queue(); loop = asyncio.get_running_loop(); due = 0
    async def out():
        while True:
            t, data = await q.get()
            if data is None: w.close(); return
            d = t - loop.time()
            if d > 0: await asyncio.sleep(d)
            w.write(data); await w.drain()
    task = asyncio.create_task(out())
    try:
        while data := await r.read(65536):
            due = max(due, loop.time() + (ms + random.uniform(0, spread)) / 1000)
            await q.put((due, data))
    except ConnectionError: pass
    await q.put((due, None)); await task
async def serve(r, w):
    r2, w2 = await asyncio.open_connection('127.0.0.1', to)
    await asyncio.gather(pump(r, w2), pump(r2, w), return_exceptions=True)
async def main():
    s = await asyncio.start_server(serve, '127.0.0.1', listen)
    async with s: await s.serve_forever()
asyncio.run(main())
