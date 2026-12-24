import sys; exec(open('scene.py').read().replace("os.path.abspath(__file__)","os.path.abspath('scene.py')"))
for v in sys.argv[2:]: shot(v,f'/tmp/s-{v}.png',1260,840,int(sys.argv[1])); print('OK',v,flush=True)
